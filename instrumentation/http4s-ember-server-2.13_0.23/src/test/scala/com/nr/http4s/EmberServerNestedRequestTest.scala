package com.nr.http4s

import cats.effect.IO
import com.newrelic.agent.introspec.{InstrumentationTestConfig, InstrumentationTestRunner, Introspector}
import org.http4s.HttpRoutes
import org.http4s.dsl.io._
import org.http4s.implicits._
import org.junit.runner.RunWith
import org.junit.{After, Assert, Before, Test}

import java.net.URL
import scala.io.Source
import scala.util.{Try, Using}

/**
 * A request whose handler calls the same server again (as the http4s integration tests do with their
 * /http4s-ember-client route calling /joke) must produce one transaction per inbound request.
 *
 * Whether the inner request starts its own transaction currently depends on which cats-effect worker thread
 * handles it (see IOFiberTokenLeakTest), so this test is expected to be flaky until that is fixed.
 */
@RunWith(classOf[InstrumentationTestRunner])
@InstrumentationTestConfig(includePrefixes = Array("org.http4s", "cats.effect"))
class EmberServerNestedRequestTest {

  private val testServerHost = "127.0.0.1"
  private val emberServer = new Http4sTestServer(testServerHost,
    HttpRoutes.of[IO] {
      case GET -> Root / "outer" => IO.async_[String] { callback =>
        // The fiber suspends while another thread makes the call, as it would while waiting on client I/O.
        val caller: Thread = new Thread(new Runnable {
          override def run(): Unit = callback(get("/inner").toEither.left.map(identity))
        })
        caller.setDaemon(true)
        caller.start()
      }.flatMap(body => Ok(s"outer:$body"))
      case GET -> Root / "inner" => Ok("inner")
    }.orNotFound)

  @Before
  def setup(): Unit = emberServer.start()

  @After
  def reset(): Unit = emberServer.stop()

  private def get(path: String): Try[String] =
    Using(Source.fromURL(new URL(s"http://$testServerHost:${emberServer.port}$path")))(_.getLines().mkString)

  @Test
  def eachInboundRequestGetsItsOwnTransaction(): Unit = {
    val introspector: Introspector = InstrumentationTestRunner.getIntrospector
    val outerRequestCount = 50

    (0 until outerRequestCount).foreach { _ =>
      Assert.assertEquals("outer:inner", get("/outer").get)
    }

    val expectedTransactions = outerRequestCount * 2
    val deadline = System.currentTimeMillis() + 10000
    while (introspector.getFinishedTransactionCount() < expectedTransactions && System.currentTimeMillis() < deadline) {
      Thread.sleep(50)
    }
    val transactionCount = introspector.getFinishedTransactionCount()
    Assert.assertEquals("Each inbound request (outer and inner) should have its own transaction",
      expectedTransactions, transactionCount)
  }
}
