package com.nr.agent.instrumentation

import cats.effect.unsafe.{IORuntime, IORuntimeConfig, Scheduler}
import cats.effect.{Deferred, IO}
import com.newrelic.agent.bridge.AgentBridge
import com.newrelic.agent.introspec.{InstrumentationTestConfig, InstrumentationTestRunner}
import org.junit.runner.RunWith
import org.junit.{After, Assert, Before, Test}

import java.util.concurrent.{Callable, CountDownLatch, Executors, TimeUnit}
import scala.concurrent.duration._
import scala.concurrent.{Await, ExecutionContext, Future}

/**
 * Reproduces the flaky "inner request folded into the outer transaction" behavior seen in the http4s
 * integration tests (Blaze/Ember client calling their own server).
 *
 * A fiber that was started inside a transaction and is then suspended (e.g. waiting on socket I/O) keeps a
 * non-zero token ref count, so IOFiber.run() does not expire its token and leaves it in AgentBridge.activeToken
 * on the worker thread. A different fiber that has no token of its own (e.g. the connection fiber that handles
 * the inner request) and happens to run next on that same worker thread then sees the stale token, so
 * createScalaTxnTracer() joins the first transaction instead of starting a new one.
 *
 * A single-threaded compute pool forces the "same worker thread" case deterministically.
 */
@RunWith(classOf[InstrumentationTestRunner])
@InstrumentationTestConfig(includePrefixes = Array("cats.effect"))
class IOFiberTokenLeakTest {

  private val worker = Executors.newSingleThreadExecutor()
  private var runtime: IORuntime = _

  @Before
  def setup(): Unit = {
    val compute = ExecutionContext.fromExecutor(worker)
    val (scheduler, shutdownScheduler) = Scheduler.createDefaultScheduler()
    runtime = IORuntime(compute, compute, scheduler, () => shutdownScheduler(), IORuntimeConfig())
  }

  @After
  def teardown(): Unit = {
    runtime.shutdown()
    worker.shutdownNow()
  }

  @Test
  def tokenlessFiberDoesNotInheritTokenFromSuspendedFiberOnSameThread(): Unit = {
    implicit val ioRuntime: IORuntime = runtime

    val suspendedFiberStarted = new CountDownLatch(1)
    val release = Deferred.unsafe[IO, Unit]

    // Fiber A is created inside a transaction, so it captures that transaction's token, then suspends.
    val outerTracer = AgentBridge.instrumentation.createScalaTxnTracer()
    Assert.assertNotNull("Test setup: a transaction should have been started", outerTracer)
    val suspendedFiber = (IO(suspendedFiberStarted.countDown()) *> release.get).unsafeToFuture()
    Assert.assertTrue("Fiber A should have started", suspendedFiberStarted.await(5, TimeUnit.SECONDS))

    // Fiber B is created with no transaction in scope (as the Ember connection fiber is), and is queued behind A
    // on the same single worker thread.
    // It is constructed on a separate thread with no transaction so it cannot capture a token at construction.
    val constructor = Executors.newSingleThreadExecutor()
    val tokenSeenByUnrelatedFiber =
      try constructor.submit(new Callable[Future[AgentBridge.TokenAndRefCount]] {
        override def call() = IO(AgentBridge.activeToken.get()).unsafeToFuture()
      }).get(5, TimeUnit.SECONDS)
      finally constructor.shutdown()
    val seen = Await.result(tokenSeenByUnrelatedFiber, 5.seconds)

    release.complete(()).unsafeRunSync()
    Await.result(suspendedFiber, 5.seconds)

    Assert.assertNull("A fiber with no token must not see the token of a different, suspended fiber's transaction", seen)
  }
}
