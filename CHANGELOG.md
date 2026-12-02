# Changelog
Noteworthy changes to the agent are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.0.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## Version 9.6.0
## New features and improvements
* Normalize SQL Truncation [3115](https://github.com/newrelic/newrelic-java-agent/pull/3115)
* Decorate k8s metadata injection data for logging. [3113](https://github.com/newrelic/newrelic-java-agent/pull/3113)
* Update Oracle explain id generator [3130](https://github.com/newrelic/newrelic-java-agent/pull/3130)
* Add config to turn off the "context." prefix for context attributes on log events [3136](https://github.com/newrelic/newrelic-java-agent/pull/3136)
* URL path obfuscation support [3139](https://github.com/newrelic/newrelic-java-agent/pull/3139)
* JS loader version support [3144](https://github.com/newrelic/newrelic-java-agent/pull/3144)
* Replace CXF point cuts with instrumentation modules [3150](https://github.com/newrelic/newrelic-java-agent/pull/3150)
* Report configured endpoint Host for Spymemcached instances [3154](https://github.com/newrelic/newrelic-java-agent/pull/3154)
* Virtual thread instrumentation module [3132](https://github.com/newrelic/newrelic-java-agent/pull/3132)
* Introduce salt value to uuid creation [3173](https://github.com/newrelic/newrelic-java-agent/pull/3173)
* Address browser injection snippet gaps [3181](https://github.com/newrelic/newrelic-java-agent/pull/3181)
* Remove agent command polling; commands now returned in metric data response [3176](https://github.com/newrelic/newrelic-java-agent/pull/3176)
* Add a token creator to the Token and Tx APIs for better supportability [3210](https://github.com/newrelic/newrelic-java-agent/pull/3210)
* Obfuscate Graphql string blocks [3129](https://github.com/newrelic/newrelic-java-agent/pull/3219)
* Google Guava version bump to v33.7.2 [3225](https://github.com/newrelic/newrelic-java-agent/pull/3225)




## Fixes
* Prevent two JFRs at startup [3124](https://github.com/newrelic/newrelic-java-agent/pull/3124)
* Fix Token Linking Issue on Leaf Tracer Threads (completable-future-jdk11) [3162](https://github.com/newrelic/newrelic-java-agent/pull/3162)
* Prevent SQL metadata comments on escaped SQL commands [3187](https://github.com/newrelic/newrelic-java-agent/pull/3187)


## Version 9.5.0
## New features and improvements

* Java 27 support [3095](https://github.com/newrelic/newrelic-java-agent/pull/3095)
* AI Monitoring - Support for AWS Converse APIs [2995](https://github.com/newrelic/newrelic-java-agent/pull/2995) [3003](https://github.com/newrelic/newrelic-java-agent/pull/3003)
* Support Quarkus: rest-3.0.0 [3009](https://github.com/newrelic/newrelic-java-agent/pull/3009)
* Support Quarkus resteasy 2.14 [3018](https://github.com/newrelic/newrelic-java-agent/pull/3018)
* Support Spring Boot Actuator v4 [3040](https://github.com/newrelic/newrelic-java-agent/pull/3040)
* Support for Ktor Http Clients, Http Server and Utils (Pipelines) [2892](https://github.com/newrelic/newrelic-java-agent/pull/2892) [2894](https://github.com/newrelic/newrelic-java-agent/pull/2894) [2895](https://github.com/newrelic/newrelic-java-agent/pull/2895)
* Support for Redisson 3.28.0 and up [3050](https://github.com/newrelic/newrelic-java-agent/pull/3050)
* Adobe AEM (Sling) browser script injection modules [2863](https://github.com/newrelic/newrelic-java-agent/pull/2863)
* Oracle explain plan support [3080](https://github.com/newrelic/newrelic-java-agent/pull/3080)

## Enhancements

* Add (limited) Hybrid Agent proxy support [3013](https://github.com/newrelic/newrelic-java-agent/pull/3013)
* Hybrid Agent - Logging - Allow empty message body when context attributes are present [3042](https://github.com/newrelic/newrelic-java-agent/pull/3042)
* Add hybrid audit logging [3059](https://github.com/newrelic/newrelic-java-agent/pull/3059)
* Enhance gRPC-Netty support [3063](https://github.com/newrelic/newrelic-java-agent/pull/3063)
* Enable Hybrid Agent OTLP metric retry logic [3084](https://github.com/newrelic/newrelic-java-agent/pull/3084)
* Add collector connection TTL and recovery tests [3081](https://github.com/newrelic/newrelic-java-agent/pull/3081)
* Make weave related task thread count configurable [3103](https://github.com/newrelic/newrelic-java-agent/pull/3103)
* Report Cluster Ids in Kafka Metrics [3054](https://github.com/newrelic/newrelic-java-agent/pull/3054)

## Fixes

* Properly handle exceptions thrown from the normalizer flow [3037](https://github.com/newrelic/newrelic-java-agent/pull/3037)
* Resolve Micronaut duplicate transactions/lost custom attributes issues [3085](https://github.com/newrelic/newrelic-java-agent/pull/3085)

## IAST

* Bump CSEC agent version to v1.8.0 [3065](https://github.com/newrelic/newrelic-java-agent/pull/3065) Changelog: https://github.com/newrelic/csec-java-agent/releases#release-1.8.0

## New Contributors
* @PongPong made their first contribution in https://github.com/newrelic/newrelic-java-agent/pull/3081

**Full Changelog**: https://github.com/newrelic/newrelic-java-agent/compare/v9.4.0...v9.5.0

## Version 9.4.0
## New features and improvements

- Remove linking metadata blob `@NewFields` from log4j-2.11 module [2917](https://github.com/newrelic/newrelic-java-agent/pull/2917)
- Support for cluster mode in the `lettuce-6.0` and `lettuce-6.5` modules [2922](https://github.com/newrelic/newrelic-java-agent/pull/2922)
- New instrumentation modules for Vert.x web and core 5.x [2920](https://github.com/newrelic/newrelic-java-agent/pull/2920)
- Added new Java Server Faces instrumentation modules to replace legacy point cuts [2944](https://github.com/newrelic/newrelic-java-agent/pull/2944)
- Added a new Portlet module to replace legacy point cuts [2953](https://github.com/newrelic/newrelic-java-agent/pull/2953)
- Migrate shadow plugin from `com.github.johnrengelman` to `com.gradleup` [2945](https://github.com/newrelic/newrelic-java-agent/pull/2945)
- Weave class instrumentation replacement for `HandlerMethodInvoker3PointCut` point cut [2967](https://github.com/newrelic/newrelic-java-agent/pull/2967)
- Remove `@NewField` annotations from the `jdbc-generic` module [2963](https://github.com/newrelic/newrelic-java-agent/pull/2963)
- Remove HandlerMethodInvokerPointCut point cut [2977](https://github.com/newrelic/newrelic-java-agent/pull/2977)
- Remove SpringPointCut point cut [2990](https://github.com/newrelic/newrelic-java-agent/pull/2990)
- Add new `http.request.method` attribute to all external call spans [2985](https://github.com/newrelic/newrelic-java-agent/pull/2985) [3010](https://github.com/newrelic/newrelic-java-agent/pull/3010)
- Adds support for decorating JFR data with APM labels (as configured in the java agent) [3007](https://github.com/newrelic/newrelic-java-agent/pull/3007)
- [Hybrid Agent] Decorate OpenTelemetry dimensional metrics with `otlp_resource_attributes` from connect response [2956](https://github.com/newrelic/newrelic-java-agent/pull/2956)

## Fixes

- Fix MDC leak issue in the `apache-log4j-2.11 module` [2926](https://github.com/newrelic/newrelic-java-agent/pull/2926)
- Remove `java.rmi` namespaced exceptions [2932](https://github.com/newrelic/newrelic-java-agent/pull/2932)
- Use Jakarta servlet exception attribute in the `wildfly-27` module [2929](https://github.com/newrelic/newrelic-java-agent/pull/2929)
- Serverless mode now sends payload to the console if file pipe not written [2975](https://github.com/newrelic/newrelic-java-agent/pull/2975)
- Change `ForceRestartException` log to `INFO` [2989](https://github.com/newrelic/newrelic-java-agent/pull/2989)
- New build time `Patcher` instance to remove problem enum values from the shadowed jspecify library `@NullMarked` class [2982](https://github.com/newrelic/newrelic-java-agent/pull/2982)
- Segment instance cleanup for Netty Reactor HTTP calls [3004](https://github.com/newrelic/newrelic-java-agent/pull/3004)
- Fix transaction linking metadata during some async operations  [3006](https://github.com/newrelic/newrelic-java-agent/pull/3006)

## Version 9.3.0
## New features and improvements
- Add log_level_denylist config to default yaml [2830](https://github.com/newrelic/newrelic-java-agent/pull/2830)
- Solr 9 JMX module
  [2821](https://github.com/newrelic/newrelic-java-agent/pull/2821)
- New centralized token counting strategy for capturing token counts from LLM Responses. [2837](https://github.com/newrelic/newrelic-java-agent/pull/2837)
- Support for capturing JDBC batch operations; specifically the addBatch() and executeBatch() methods. [2840](https://github.com/newrelic/newrelic-java-agent/pull/2840)
- XML RPC instrumentation module to replace legacy point cut [2841](https://github.com/newrelic/newrelic-java-agent/pull/2841)
- Add a new JFR specific config `jfr.use_display_name`. If set to true, the agent will set the JFR host name to the value in the `process_host.display_name` configuration. The default is false to preserve old behavior.
  If jfr.use_display_name is true but the display_name config is empty, the JfrService will fallback to the old behavior for the host name.
```
common: &default_settings
  jfr:
    use_display_name: true
```
[2847](https://github.com/newrelic/newrelic-java-agent/pull/2847)
- Remove unneeded segment creation in java.xmlrpc module [2853](https://github.com/newrelic/newrelic-java-agent/pull/2853)
- Update aws-bedrock-runtime-2.20 Module with a new token counting strategy for each of the models.
  [2845](https://github.com/newrelic/newrelic-java-agent/pull/2845)
- New license key obfuscation algorithm
  [2864](https://github.com/newrelic/newrelic-java-agent/pull/2864)
- Support for Micronaut Http Clients versions 3.5.0+ [2834](https://github.com/newrelic/newrelic-java-agent/pull/2834)
- Support for Apache Camel 3.9.0 and up
  [2896](https://github.com/newrelic/newrelic-java-agent/pull/2896)
  [2901](https://github.com/newrelic/newrelic-java-agent/pull/2901)
- Support for Kafka Clients 4.0.0 and up [2896](https://github.com/newrelic/newrelic-java-agent/pull/2896)
- Internal dependency Log4j Core Upgrade from 2.17.1 to 2.25.4 [2833](https://github.com/newrelic/newrelic-java-agent/pull/2833)
- AWS DAX Support starting from 2.0.0 to latest [2873](https://github.com/newrelic/newrelic-java-agent/pull/2873)
- Add instrumentation for Spring AI completion and embedding clients for versions 1.0.0 and up.  This adds new instrumentation modules:
```
spring-ai-client-chat-1.0.0
spring-ai-model-1.0.0
```
[2842](https://github.com/newrelic/newrelic-java-agent/pull/2842)
- Core Tracing - Drop SpanEvents and Re-Parent dropped SpanLinks [2881](https://github.com/newrelic/newrelic-java-agent/pull/2881)
- Pointcut replacements
  * Remove SpringDispatcherPointCut and SpringExceptionHandlerPointCut and instead move the functionality into our Spring instrumentation modules.
  * Replace HandlerInterceptorPointCut
    [2871](https://github.com/newrelic/newrelic-java-agent/pull/2871)
    [2886](https://github.com/newrelic/newrelic-java-agent/pull/2886)
- Support Micronaut’s BlockingHttpClient [2860](https://github.com/newrelic/newrelic-java-agent/pull/2860)
- Add support for AI Model Context Protocol 1.0.0 to latest. [2880](https://github.com/newrelic/newrelic-java-agent/pull/2880)

## Fixes

- Fix coroutines instrumentation. Fixes include:
  * Better tracking of asynchronous behavior by instrumenting gaps that were found where execution can jump to another thread.
  * Better naming on Coroutines and Continuations. Existing naming was too generic. New naming identifies according to whether it is started via runBlocking, async, withContext or launch.
  * Removed some utility methods that were no longer used
    [2802](https://github.com/newrelic/newrelic-java-agent/pull/2802)
- Fixes excessive number of unexpired async tokens when instrumenting Micronaut. [2792](https://github.com/newrelic/newrelic-java-agent/pull/2792)
- Resolution of Mule 4.9 IllegalAccessError [2859](https://github.com/newrelic/newrelic-java-agent/pull/2859)
- Fix a mis-recording of the Instrumented and Kept metrics for Core Tracing, as they were originally being recorded as a time metric. [2881](https://github.com/newrelic/newrelic-java-agent/pull/2881)

## Version 9.2.0
## New features and improvements
- Adds Java 26 support [2734](https://github.com/newrelic/newrelic-java-agent/pull/2734)
- Adds Serverless mode for AWS Lambda monitoring with the Java agent [2609](https://github.com/newrelic/newrelic-java-agent/pull/2734) [2615](https://github.com/newrelic/newrelic-java-agent/pull/2734) [2625](https://github.com/newrelic/newrelic-java-agent/pull/2734) [2633](https://github.com/newrelic/newrelic-java-agent/pull/2734) [2640](https://github.com/newrelic/newrelic-java-agent/pull/2734) [2641](https://github.com/newrelic/newrelic-java-agent/pull/2734) [2647](https://github.com/newrelic/newrelic-java-agent/pull/2734) [2673](https://github.com/newrelic/newrelic-java-agent/pull/2734) [2716](https://github.com/newrelic/newrelic-java-agent/pull/2734) [2721](https://github.com/newrelic/newrelic-java-agent/pull/2734) [2735](https://github.com/newrelic/newrelic-java-agent/pull/2734) [2723](https://github.com/newrelic/newrelic-java-agent/pull/2734) [2740](https://github.com/newrelic/newrelic-java-agent/pull/2734) [2769](https://github.com/newrelic/newrelic-java-agent/pull/2734) [2782](https://github.com/newrelic/newrelic-java-agent/pull/2734) [2794](https://github.com/newrelic/newrelic-java-agent/pull/2734) [2797](https://github.com/newrelic/newrelic-java-agent/pull/2734) [2796](https://github.com/newrelic/newrelic-java-agent/pull/2734) [2806](https://github.com/newrelic/newrelic-java-agent/pull/2734)
- Adds new `application_logging.forwarding.log_level_denylist` config [2764](https://github.com/newrelic/newrelic-java-agent/pull/2734)
- Implements region aware event/metric ingest URIs [2749](https://github.com/newrelic/newrelic-java-agent/pull/2734) [2790](https://github.com/newrelic/newrelic-java-agent/pull/2734) [2790](https://github.com/newrelic/newrelic-java-agent/pull/2734)
- Adds support for associating logs to corresponding entity when `enable_auto_app_naming` is `true` [2627](https://github.com/newrelic/newrelic-java-agent/pull/2734)
- Add `opentelemetry-sdk-extension-autoconfigure-1.59.0` instrumentation for OpenTelemetry 1.59.0+ [2786](https://github.com/newrelic/newrelic-java-agent/pull/2734)
- Adds support for associating adaptive sampler to corresponding entity when `enable_auto_app_naming` is `true` [2805](https://github.com/newrelic/newrelic-java-agent/pull/2734)
- Adds supportability metrics for each entity created when `enable_auto_app_naming` is `true` [2808](https://github.com/newrelic/newrelic-java-agent/pull/2734)
- Implements Cloud Metadata Bypass Proxy config [2791](https://github.com/newrelic/newrelic-java-agent/pull/2734)
- Adds support for multiple versions of Caffeine in the agent [2807](https://github.com/newrelic/newrelic-java-agent/pull/2734)
- Adds support for explain plans that utilize SQL arrays [2815](https://github.com/newrelic/newrelic-java-agent/pull/2734)
- Adds generic 'Queue' as a transport type [2820](https://github.com/newrelic/newrelic-java-agent/pull/2734)
- Adds support for Reactor Netty Http client calls [2817](https://github.com/newrelic/newrelic-java-agent/pull/2734)

## Fixes
- Fixes an edge case where ill-formed payloads caused an NPE when accessing the `sampled` field on the NR payload [2762](https://github.com/newrelic/newrelic-java-agent/pull/2734)
- Expires Tokens when a Reactive Subscription is canceled [2798](https://github.com/newrelic/newrelic-java-agent/pull/2734)
- Adds logic to manually evict any dead threads from the `TheadTracker` cache to prevent a memory leak [2811](https://github.com/newrelic/newrelic-java-agent/pull/2734)
- Resolves a deadlock between harvest thread and JVM shutdown thread [2539](https://github.com/newrelic/newrelic-java-agent/pull/2734)

## Version 9.1.0
## New features and improvements
- **_The Java Hybrid Agent_**: offering a "best-of-both-worlds" experience by combining New Relic’s deep visibility with [OpenTelemetry API compatibility](https://docs.newrelic.com/docs/apm/agents/manage-apm-agents/opentelemetry-api-support/). This release includes comprehensive support for the OpenTelemetry Tracing, Metrics, and Logs APIs, as well as standalone library and native framework instrumentation. Key enhancements like Span Links and Events on Spans are now available, ensuring seamless interoperability in mixed-mode environments.

    - Update hybrid agent config based on spec changes by @jasonjkeller in [2738](https://github.com/newrelic/newrelic-java-agent/pull/2738)

    - Hybrid Agent OpenTelemetry API Support by @jasonjkeller in [2711](https://github.com/newrelic/newrelic-java-agent/pull/2711)
    - OTel Bridge API support by @sdaubin in [1886](https://github.com/newrelic/newrelic-java-agent/pull/1886)

- Enhancements to coroutine ignores by @dhilpipre in [2726](https://github.com/newrelic/newrelic-java-agent/pull/2726)
- Add agent metadata action - @mvicknr in [2732](https://github.com/newrelic/newrelic-java-agent/pull/2732), [2745](https://github.com/newrelic/newrelic-java-agent/pull/2745)

## Fixes

- Fix broken trace propagation with w3c headers by @jasonjkeller in [2299](https://github.com/newrelic/newrelic-java-agent/pull/2299)
- Fix multihost preference config @jtduffy in [2720](https://github.com/newrelic/newrelic-java-agent/pull/2720 )
- Fixed problem where suspend ignores was not being read by @dhilpipre in [2663](https://github.com/newrelic/newrelic-java-agent/pull/2663)

## Version 9.0.0
## New features and improvements

- Add config to delete stale agent temp jars on startup by @jtduffy in [2676](https://github.com/newrelic/newrelic-java-agent/pull/2676)
- Add "inclusion" option to compliment the exclude configuration for selectively instrumenting applications @jtduffy in [2638](https://github.com/newrelic/newrelic-java-agent/pull/2638)
  - To use this feature, set the environment variable `NEW_RELIC_STARTUP_JAVA_ARTIFACT_INCLUDES` or system property `newrelic.config.startup_java_artifact_includes`. Specify the artifacts that should be instrumented as a comma-separated list.

## Fixes

- Resolve IllegalAccessError by moving wrapper class out of S3AsyncClient_Instrumentation by @jtduffy in [2503](https://github.com/newrelic/newrelic-java-agent/pull/2503)
- Fix mislabeled instrumentation version on log events in logback-classic-1.5.20 by @jasonjkeller in [2594](https://github.com/newrelic/newrelic-java-agent/pull/2594)
- Fixed logging message for max attribute value by @jeffalder in [2680](https://github.com/newrelic/newrelic-java-agent/pull/2680)
- Corrected Trace ratio and Probability sampler priorities by @jtduffy in [2583](https://github.com/newrelic/newrelic-java-agent/pull/2583)

## Removals

- Removes deprecated jdbc-inet-* modules by @obenkenobi in [2572](https://github.com/newrelic/newrelic-java-agent/pull/2572)
- Removes deprecated java.completable-future-jdk8 instrumentation by @obenkenobi in [2562](https://github.com/newrelic/newrelic-java-agent/pull/2562)
- Removes aws wrap instrumentation by @obenkenobi in [2567](https://github.com/newrelic/newrelic-java-agent/pull/2567)
- Removes jdbc-sybase-6 module by @obenkenobi in [2614](https://github.com/newrelic/newrelic-java-agent/pull/2614)
- Removes play 2.3 instrumentation by @obenkenobi in [2568](https://github.com/newrelic/newrelic-java-agent/pull/2568)
- Removes deprecated thrift-0.8 module by @obenkenobi in [2569](https://github.com/newrelic/newrelic-java-agent/pull/2569)
- Removes deprecated solr 4.0 & 5.0 modules by @obenkenobi in [2570](https://github.com/newrelic/newrelic-java-agent/pull/2570)
- Removes deprecated module grails-1.3 by @obenkenobi in [2573](https://github.com/newrelic/newrelic-java-agent/pull/2573)
- Removes deprecated module hibernate-3.3 by @obenkenobi in [2574](https://github.com/newrelic/newrelic-java-agent/pull/2574)
- Removes deprecated footer injection API by @sharvath-newrelic in [2620](https://github.com/newrelic/newrelic-java-agent/pull/2620)
- Removes deprecated Struts 1 pointcuts by @obenkenobi in [2561](https://github.com/newrelic/newrelic-java-agent/pull/2561)
- Removes deprecated module glassfish-3 by @sharvath-newrelic in [2575](https://github.com/newrelic/newrelic-java-agent/pull/2575)
- Removes deprecated rabbit-amqp modules 2.5.0, 2.4.1, 1.7.2 by @obenkenobi in [2571](https://github.com/newrelic/newrelic-java-agent/pull/2571)
- Removes deployment marker function by @jtduffy in [2589](https://github.com/newrelic/newrelic-java-agent/pull/2589)

## Version 8.25.1
## Fixes
- Fixes Kotlin Coroutine error about third party implementation of CancellableContinuation @dhilpipre in [2582](https://github.com/newrelic/newrelic-java-agent/pull/2582)

## Deprecations

The following instrumentation modules are deprecated and will be removed in the next major release.
- `aws-wrap-0.7.0`
- `java.completable-future-jdk8`
- `play-2.3`
- `netty-3.4`
- `Struts v1`
- `spring-3.0.0`
- `thrift-0.8`
- `solr-4.0.0`
- `solr-5.0.0`
- `jdbc-inet-merlia`
- `jdbc-inet-oranxo`
- `grails-1.3`
- `rabbit-amqp-1.7.2`
- `rabbit-amqp-2.4.1`
- `rabbit-amqp-2.5.0`
- `rabbit-amqp-2.7.0`
- `glassfish-3`
- `hibernate-3.3`
- `hibernate-3.5`
- `jdbc-jtds`

## Version 8.25.0
## New features and improvements
- Adds Java 25 Support by @deleonenriqueta in [2512](https://github.com/newrelic/newrelic-java-agent/pull/2512)
- Adds support for Logback-1.5.20 by @jtduffy in [2535](https://github.com/newrelic/newrelic-java-agent/pull/2535)
- Introduces a config option to disable the execution of the `call` and `exec` SQL parser regular expressions by @jtduffy in [2490](https://github.com/newrelic/newrelic-java-agent/pull/2490)
- Adds support for Kotlin Coroutines v1.4+ by @dhilpipre in [2454](https://github.com/newrelic/newrelic-java-agent/pull/2454)
- Adds support for Kotlin Coroutines Suspend Functions generated outside of Kotlin Coroutines by @dhilpipre in [2456](https://github.com/newrelic/newrelic-java-agent/pull/2456)
- Introduces a preference config for multiple hosts during datastore detection by @jbedell-newrelic in [2508](https://github.com/newrelic/newrelic-java-agent/pull/2508)
- Adds a system property to configure the artifact skip function by @jtduffy in [2509](https://github.com/newrelic/newrelic-java-agent/pull/2509)
- Adds a configuration option allowing Spring Controller transactions to be named using the controller class name and method name by @sharvath-newrelic in [2532](https://github.com/newrelic/newrelic-java-agent/pull/2532)
- Implement SamplerConfig, centralizing all `distributed_tracing.sampler` configs into the `SamplerConfig` by @jasonjkeller in [2529](https://github.com/newrelic/newrelic-java-agent/pull/2529)
- Updated `kafka-clients-spans-0.11.0.0` producer instrumentation to use modern distributed tracing API’s with W3C Trace Context support by @sharvath-newrelic in [2516](https://github.com/newrelic/newrelic-java-agent/pull/2516)


## Fixes
- Fixes parsing of error class names by @sharvath-newrelic in [2497](https://github.com/newrelic/newrelic-java-agent/pull/2497)
- Fixed a potential memory issue caused by excessively large stack traces in error logging by @jtduffy in [2498](https://github.com/newrelic/newrelic-java-agent/pull/2498)
- Clarify logging messages for invalid attributes on custom events and logging events by @sharvath-newrelic in [2501](https://github.com/newrelic/newrelic-java-agent/pull/2501)

## Deprecations

The following instrumentation modules are deprecated and will be removed in the next major release.
- `aws-wrap-0.7.0`
- `java.completable-future-jdk8`
- `play-2.3`
- `netty-3.4`
- `Struts v1`
- `spring-3.0.0`
- `thrift-0.8`
- `solr-4.0.0`
- `solr-5.0.0`
- `jdbc-inet-merlia`
- `jdbc-inet-oranxo`
- `grails-1.3`
- `rabbit-amqp-1.7.2`
- `rabbit-amqp-2.4.1`
- `rabbit-amqp-2.5.0`
- `rabbit-amqp-2.7.0`
- `glassfish-3`
- `hibernate-3.3`
- `hibernate-3.5`
- `jdbc-jtds`


## Version 8.24.0
## New features and improvements

- Support MongoDB Reactive Streams 5.2.0 and up by @obenkenobi in [2465](https://github.com/newrelic/newrelic-java-agent/pull/2465)
- Jedis 6 support by @kanderson250 in [2466](https://github.com/newrelic/newrelic-java-agent/pull/2466)

## Fixes

- CouchBase: Add skip class to prevent double instrumentation by @jtduffy in [2462](https://github.com/newrelic/newrelic-java-agent/pull/2462)
- Spring WebClient 5.x: Only wrap headers instead of the entire response by @jtduffy in [2464](https://github.com/newrelic/newrelic-java-agent/pull/2464)

## Deprecations

- `aws-wrap-0.7.0`
- `java.completable-future-jdk8`
- `play-2.3`
- `netty-3.4`
- `Struts v1`


## Version 8.23.0
## New features and improvements
- Update to support v24 of graphql by @jtduffy in [2425](https://github.com/newrelic/newrelic-java-agent/pull/2425)
- Add lettuce 6.5 instrumentation by @kanderson250 in [2430](https://github.com/newrelic/newrelic-java-agent/pull/2430)
- Bump commons-lang version to 3.18.0 by @jtduffy in [2421](https://github.com/newrelic/newrelic-java-agent/pull/2421)
- Add lettuce dbName to datastore params where available by @kanderson250 in [2423](https://github.com/newrelic/newrelic-java-agent/pull/2423)
- Add an environment variable to skip implementing certain applications. The environment variable name is  `NEW_RELIC_STARTUP_JAVA_ARTIFACT_SKIPS`. The value of it is a comma separated list of main classes, executable jar files or Java based tools/apps that the agent should NOT instrument (e.g. `NEW_RELIC_STARTUP_JAVA_ARTIFACT_SKIPS=keytool,myapp.jar,IgnoreThisClass`) by @jtduffy in [2433](https://github.com/newrelic/newrelic-java-agent/pull/2433)

## Fixes

- Fix a bug where SQS messages with 8 attributes are not sent to AWS. SQS messages need less then 8 attributes to pass distributed trace headers by @obenkenobi in [2422](https://github.com/newrelic/newrelic-java-agent/pull/2422)
- Trim the "Subscriptions" bit off the end of the topic name in azure service bus client by @jbedell-newrelic in [2440](https://github.com/newrelic/newrelic-java-agent/pull/2440)
- Fix AutoConfiguredOpenTelemetrySdk config by @jasonjkeller in [2451](https://github.com/newrelic/newrelic-java-agent/pull/2451)

## Deprecations

The following instrumentation modules are deprecated and will be removed in the next major release:

- `aws-wrap-0.7.0`
- `java.completable-future-jdk8`
- `play-2.3`
- `netty-3.4`
- `Struts v1`


## Version 8.22.0
## New features and improvements

* Azure ServiceBus 7.15.0 instrumentation by @jbedell-newrelic in [2384](https://github.com/newrelic/newrelic-java-agent/pull/2384)
* Linking metadata for Azure App services by @jbedell-newrelic in [2399](https://github.com/newrelic/newrelic-java-agent/pull/2399)
* Connection errors now logged at SEVERE by @jtduffy in [2377](https://github.com/newrelic/newrelic-java-agent/pull/2377)
* Log and obfuscate invalid keys added as attributes to logs and events by @jtduffy in [2388](https://github.com/newrelic/newrelic-java-agent/pull/2388)
* Remove MonoFlatMapMain Instrumentation by @deleonenriqueta in [2400](https://github.com/newrelic/newrelic-java-agent/pull/2400)

## Fixes

* Relocate IntelliJ annotations library by @meiao in [2383](https://github.com/newrelic/newrelic-java-agent/pull/2383)
* Support server side sampling_target configuration by @jtduffy in [2386](https://github.com/newrelic/newrelic-java-agent/pull/2386)

## Deprecations

The following instrumentation modules are deprecated and will be removed in the next major release:

- `aws-wrap-0.7.0`
- `java.completable-future-jdk8`
- `play-2.3`
- `netty-3.4`
- `Struts v1`

## Version 8.21.0
## New features and improvements

- Enhances visibility into Reactor `Mono.flatMap` calls in https://github.com/newrelic/newrelic-java-agent/pull/2308
- Adds new instrumentation for Spring-Kafka and distributed tracing when using the core Kafka client library in https://github.com/newrelic/newrelic-java-agent/pull/2312
- Adds `KafkaConsumerConfig` event support for Kafka 3.7+ in https://github.com/newrelic/newrelic-java-agent/pull/2358

## Fixes

- Fixes the `distributed_tracing.sampler` config in https://github.com/newrelic/newrelic-java-agent/pull/2330
- Fixes an Illegal Access Error that can occur when using Scala 2.12 and JDK 11. In cases where Scala 2.12 is not detectable by the agent (we check the system classloader for this - notably, sbt will load Scala classes into custom Scala loaders), there is also a feature flag to manually enable the fix via system property `-Dnewrelic.config.class_transformer.illegal_access_fix=true` in https://github.com/newrelic/newrelic-java-agent/pull/2334
- Fix netty 'Unknown' transactions [2274](https://github.com/newrelic/newrelic-java-agent/pull/2274) [2355](https://github.com/newrelic/newrelic-java-agent/pull/2355)
  - This fix moves previous netty instrumentation changes behind a feature flag, which provides additional visibility in some cases involving HTTP2 transactions. To reenable this granularity (at the possible cost of seeing ‘Unknown’ transactions), use the config setting:

  ```yaml
    netty:
      http2:
        frame_read_listener:
          start_transaction: true
  ```
  - 8.20 has a logic error in the agent config so the fix is only official in agent version 8.21 and up.
- Adds a restriction on when to add distributed trace headers for SQS messages. This is based on how large the contents of a message is in bytes and the and the size of attributes. Messages with size greater than 251 KB and/or with 9 or more attributes are excluded from getting distributed trace headers added in https://github.com/newrelic/newrelic-java-agent/pull/2353
- Allows the `org.crac` JAR to be shadowed to prevent conflicts with customer environments. by @jbedell-newrelic in https://github.com/newrelic/newrelic-java-agent/pull/2344
- Backports changes made in PR #1927 to prevent `NullPointerExceptions` to older versions of the `vertx-core` instrumentation in https://github.com/newrelic/newrelic-java-agent/pull/2327
- Prevents excessive transaction segments from being created by `HttpUrlConnection` method calls (e.g. `getInputStream`) when they are not associated with an external call. This behavior can be controlled by the following config options: `NEW_RELIC_CLASS_TRANSFORMER_COM_NEWRELIC_INSTRUMENTATION_HTTPURLCONNECTION_VERBOSE=false`, sys prop `-Dnewrelic.config.class_transformer.com.newrelic.instrumentation.httpurlconnection.verbose=false`, or equivalent stanza in `newrelic.yml`. Default setting is `true` (i.e. non-external `getInputStream` and other response handler methods will be reported as before). in https://github.com/newrelic/newrelic-java-agent/pull/2365

## Security

- Upgrades the `com.newrelic.agent.java:infinite-tracing-protobuf` for better security with infinite tracing in https://github.com/newrelic/newrelic-java-agent/pull/2339
- Replaces `snakeyaml` with `com.konloch:safeyaml` to address a security vulnerability in https://github.com/newrelic/newrelic-java-agent/pull/2333

## Deprecations

The following instrumentation modules are deprecated and will be removed in the next major release:

- `aws-wrap-0.7.0`
- `java.completable-future-jdk8`
- `play-2.3`
- `netty-3.4`
- `Struts v1`

## IAST

CSEC Version Update to 1.7.0 in https://github.com/newrelic/newrelic-java-agent/pull/2348
Changelog: https://github.com/newrelic/csec-java-agent/releases/tag/1.7.0

**Full Changelog**: https://github.com/newrelic/newrelic-java-agent/compare/v8.20.0...v8.21.0

## Version 8.20.0
## New features and improvements

- Support for CRaC [2250](https://github.com/newrelic/newrelic-java-agent/pull/2250)
- Support for JDK24 [2284](https://github.com/newrelic/newrelic-java-agent/pull/2284)
- Add sampling options when an inbound traceparent exists  [2279](https://github.com/newrelic/newrelic-java-agent/pull/2279)
  - These options define how the agent should handle sampling of spans, depending on sampling decisions that were made for their parent span by an upstream entity. The configuration options `remote_parent_sampled` and `remote_parent_not_sampled` specify what to do in the case the parent span was sampled or not sampled, respectively. See the [documentation](https://docs.newrelic.com/docs/apm/agents/java-agent/configuration/java-agent-configuration-config-file/#dt-sampler-remote-parent-sampled) for full configuration details.
- Support for Undertow as a stand-alone module [2269](https://github.com/newrelic/newrelic-java-agent/pull/2269)
  - This instrumentation is disabled by default to avoid conflicts with existing Wildfly instrumentation. To enable this instrumentation for stand-alone Undertow server apps, use the configuration setting:

  ```yaml
   class_transformer:
     com.newrelic.instrumentation.undertow-server-1.1.0:
       enabled: true
  ```

- Support for Couchbase Client [2203](https://github.com/newrelic/newrelic-java-agent/pull/2303)
  - If the [Couchbase Client Experimental Module](https://github.com/newrelic-experimental/newrelic-java-couchbase) is currently in use, remove it from your extensions directory before upgrading to this version of the Java Agent.

## Fixes

- ~Fix netty 'Unknown' transactions [2274](https://github.com/newrelic/newrelic-java-agent/pull/2274)~
 	- ~This fix moves previous netty instrumentation changes behind a feature flag, which provides additional visibility in some cases involving HTTP2 transactions. To reenable this granularity (at the possible cost of seeing ‘Unknown’ transactions), use the config setting~:
  ```yaml
    netty:
      http2:
        frame_read_listener:
          start_transaction: true
  ```

- Refactor AWS docker id fetch to use 5s timeout [2275](https://github.com/newrelic/newrelic-java-agent/pull/2275)
- Feature flag to apply Kotlin `ArrayIndexOutOfBoundsException` fix to all methods [2307](https://github.com/newrelic/newrelic-java-agent/pull/2307 )
  - This fix addresses errors that may be seen when running the Java Agent in an environment where Kotlin suspends functions are used. To use this fix, set the system property `-Dnewrelic.config.class_transformer.clear_return_stacks=true`
- Prevent cache lock for long DB statement parsing [2294](https://github.com/newrelic/newrelic-java-agent/pull/2294)
- Add config to specify whether java.sql is loaded by platform classloader [2267](https://github.com/newrelic/newrelic-java-agent/pull/2267)

## Deprecations

The following instrumentation modules are deprecated and will be removed in the next major release:

- `aws-wrap-0.7.0`
- `java.completable-future-jdk8`
- `play-2.3`
- `netty-3.4`
- `Struts v1`

## Version 8.19.0
## New features and improvements

- Support Adding Labels to APM Forwarded Logs by @deleonenriqueta [2238](https://github.com/newrelic/newrelic-java-agent/pull/2238)
- Update Config File to Include APM Forwarded Log Labels Options by @deleonenriqueta [2246](https://github.com/newrelic/newrelic-java-agent/pull/2246)
- Add response attributes for http4s server modules by @kanderson250 [2243](https://github.com/newrelic/newrelic-java-agent/pull/2243)
- Default proxy_scheme setting to "http" by @jtduffy [2230](https://github.com/newrelic/newrelic-java-agent/pull/2230)
- Add support for server-side application logging configs by @obenkenobi [2259](https://github.com/newrelic/newrelic-java-agent/pull/2259)

## Fixes
- invokeSuspend edge case fix by @kanderson250 [2228](https://github.com/newrelic/newrelic-java-agent/pull/2228)
- Rename and reenable aws sqs modules by @kanderson250 [2258](https://github.com/newrelic/newrelic-java-agent/pull/2258)
- Update JFR service to run as a daemon by @kanderson250 [2245](https://github.com/newrelic/newrelic-java-agent/pull/2245)

## IAST
- CSEC Version bump to 1.6.1 [2252](https://github.com/newrelic/newrelic-java-agent/pull/2252)
- Changelog: https://github.com/newrelic/csec-java-agent/releases/tag/1.6.1


## Version 8.18.0
## New features and improvements

- Add scala3 source detection by @kanderson250
- Vertx: decrease amount of tokens created by @meiao
- Instrumentation module for Struts2 v6.7.0 by @jtduffy
- Kafka 3.9 support by @meiao
- Sqs distributed trace by @obenkenobi
- Kafka clients node metrics by @meiao
## Fixes

- Fix edge case in JsonTemplateLayout with certain escaped sequences by @jtduffy
- Correct Apdex on transaction event if an error is present by @jtduffy
- Don't add null port to hostname attribute on JFR events by @jasonjkeller
- Fix memory issue with httpclient-5.0 instrumentation by @jasonjkeller

## Version 8.17.0
## New features and improvements

- Add support for jdbc-mariadb 3.0.0 till latest and r2dbc-mariadb 1.1.2 till latest - credit to @dhilpipre - clone of 2142 by @jtduffy in [2146](https://github.com/newrelic/newrelic-java-agent/pull/2146)
- Auto discover AWS account ID in the DynamoDB instrumentation by @meiao in [2148](https://github.com/newrelic/newrelic-java-agent/pull/2148)
- Auto discover AWS account ID in the Lambda sdk instrumentation by @meiao in [2167](https://github.com/newrelic/newrelic-java-agent/pull/2167)
- Support pekko-http on scala 3 for versions 1.0.0 till latest by @kanderson250 in [2163](https://github.com/newrelic/newrelic-java-agent/pull/2163)
- Allow JFR queue size and harvest interval to be configured via agent config by @jtduffy in [2168](https://github.com/newrelic/newrelic-java-agent/pull/2168)
  New configs are:
```
  jfr:
    # The time interval, in seconds, of how often JFR data is sent to New Relic.
    # The default is 10 seconds.
    harvest_interval: 10

    # The size of the queue used to store JFR events. Increasing this can reduce gaps in JFR reported data
    # but can also cause resource issues in the agent or cause data to be dropped if backend pipeline
    # limits are exceeded.
    # See: https://docs.newrelic.com/docs/data-apis/ingest-apis/event-api/introduction-event-api/#limits
    #      https://docs.newrelic.com/docs/data-apis/ingest-apis/metric-api/metric-api-limits-restricted-attributes/
    # Default is 250000
    queue_size: 250000
```
- Add AWS Firehose SDK Instrumentation for versions 2.1.0 till latest by @obenkenobi in [2149](https://github.com/newrelic/newrelic-java-agent/pull/2149)
- Implement a new instrumentation module for r2dbc-mysql 1.1.3+ by @jbedell-newrelic in [2169](https://github.com/newrelic/newrelic-java-agent/pull/2169)
- Memory usage reduced for the r2dbc-mssql and m2dbc-mysql modules by @jbedell-newrelic in [2169](https://github.com/newrelic/newrelic-java-agent/pull/2169)
- Log when multiple, different, traceparent headers found on inbound request and only report `invalid parent header count` supportability metric when that scenario occurs by @jtduffy in [2154](https://github.com/newrelic/newrelic-java-agent/pull/2154)
- Expected NPE in noticeTracer no longer logs full stack trace by @jasonjkeller in [2143](https://github.com/newrelic/newrelic-java-agent/pull/2143)

## Fixes

- Resolved a potential token timeout issue with the reactor-3.3.0 module by @jbedell-newrelic in [2169](https://github.com/newrelic/newrelic-java-agent/pull/2169)

## IAST

- CSEC version bump to 1.6.0 [2173](https://github.com/newrelic/newrelic-java-agent/pull/2173)
- Changelog: https://github.com/newrelic/csec-java-agent/releases/tag/1.6.0


## Version 8.16.0
## New features and improvements

- Obfuscate JVM properties [2114](https://github.com/newrelic/newrelic-java-agent/pull/2114)
The Java agent will now obfuscate values passed to JVM properties. For example: `-Dprop=12345` will now be sent as `-Dprop=obfuscated`. The [documentation](https://docs.newrelic.com/docs/apm/agents/java-agent/configuration/java-agent-configuration-config-file/#jvm-properties-obfuscation) has information on how to disable obfuscation and how to add exceptions.

- Cloud API [2081](https://github.com/newrelic/newrelic-java-agent/pull/2081)
The Cloud API allows cloud provider account information to be provided to the agent. This will allow the agent to populate the `cloud.resource_id` attribute in calls to select cloud services.
The [API documentation](https://docs.newrelic.com/docs/apm/agents/java-agent/api-guides/guide-using-java-agent-api/#additional) has information on how to use it programmatically.
This information can also be provided using a [configuration option](https://docs.newrelic.com/docs/apm/agents/java-agent/configuration/java-agent-configuration-config-file/#aws-account_id).

- Support distributed tracing for Kafka Stream 3.7.x [2095](https://github.com/newrelic/newrelic-java-agent/pull/2095)
- Report if agent was installed via Azure site extension [2094](https://github.com/newrelic/newrelic-java-agent/pull/2094)
- Lazy initialization of GUIDs on DefaultTracers [2088](https://github.com/newrelic/newrelic-java-agent/pull/2088)
- Java HttpClient:  Addition of status code to reported externals [2089](https://github.com/newrelic/newrelic-java-agent/pull/2089)
- AWS Lambda: populate `cloud.resource_id` using data from Cloud API [2115](https://github.com/newrelic/newrelic-java-agent/pull/2115)
- Kinesis Data Streams: populate `cloud.resource_id` [2112](https://github.com/newrelic/newrelic-java-agent/pull/2112)
- DynamoDB: populate `cloud.resource_id` [2113](https://github.com/newrelic/newrelic-java-agent/pull/2113)

## Fixes

- Use recordResponseTimeMetric instead of recordMetric [2128](https://github.com/newrelic/newrelic-java-agent/pull/2128)
- Use WeakReference HttpUrlConnection instrumentation [2082](https://github.com/newrelic/newrelic-java-agent/pull/2082)
- Fix a bug where Jetty 12 would not properly link distributed traces [2140](https://github.com/newrelic/newrelic-java-agent/pull/2140)
- Update to JFR daemon 1.13.0 [2129](https://github.com/newrelic/newrelic-java-agent/pull/2129)
  This update changes the HTTP client used, which caused problems with some proxies.

## IAST

- CSEC version bump to 1.5.1 [2076](https://github.com/newrelic/newrelic-java-agent/pull/2076)
- Changelog: https://github.com/newrelic/csec-java-agent/releases/tag/1.5.1


## Version 8.15.0
## New features and improvements

- Addition of AWS Lambda SDK instrumentation [1998](https://github.com/newrelic/newrelic-java-agent/pull/1998)
- Reporting of Flyway migration events [2021](https://github.com/newrelic/newrelic-java-agent/pull/2021)
- Add support for using an environment variable for config file location [2022](https://github.com/newrelic/newrelic-java-agent/pull/2022)
- Support AWS Kinesis V1 and V2 SDKs [2031](https://github.com/newrelic/newrelic-java-agent/pull/2031)
- Addition of kafka-clients-node-metrics-3.7.0 Instrumentation module [2039](https://github.com/newrelic/newrelic-java-agent/pull/2039)
- Add instrumentation for glassfish-jul-extension logging library [2049](https://github.com/newrelic/newrelic-java-agent/pull/2049)
- Java 23 support [2055](https://github.com/newrelic/newrelic-java-agent/pull/2055)
- Support reporting of ECS Fargate Docker ids [2050](https://github.com/newrelic/newrelic-java-agent/pull/2050)
- Actuator endpoint transaction naming for Spring Boot 3 [2077](https://github.com/newrelic/newrelic-java-agent/pull/2077)

## Fixes

- Slick 3.5.0 instrumentation bug fix [2025](https://github.com/newrelic/newrelic-java-agent/pull/2025)
- Protect against Http2Headers methods throwing exceptions in Netty instrumentation [2042](https://github.com/newrelic/newrelic-java-agent/pull/2042)
- Fix an issue where the Kinesis instrumentation is generating ERROR logs due to a NullPointerException [2052](https://github.com/newrelic/newrelic-java-agent/pull/2052)

## IAST

- CSEC version bump to 1.5 [2076](https://github.com/newrelic/newrelic-java-agent/pull/2076)
- Changelog: https://github.com/newrelic/csec-java-agent/releases/tag/1.5.0

## Version 8.14.0
## New features and improvements

* The Java agent supports disabling AI Monitoring at the account/organization level [1972](https://github.com/newrelic/newrelic-java-agent/pull/1972)
* HikariCP instrumentation now captures additional metrics [1976](https://github.com/newrelic/newrelic-java-agent/pull/1976)
* Adds new instrumentation module for `kafka-clients-metrics-3.7.0` [2001](https://github.com/newrelic/newrelic-java-agent/pull/2001)
* Adds new instrumentation module for `jedis-5.0.0` [1969](https://github.com/newrelic/newrelic-java-agent/pull/1969)
* Adds new instrumentation module for `vertx-sqlclient-4.4.2` [2004](https://github.com/newrelic/newrelic-java-agent/pull/2004)
* The `newrelic-scala-api` for Scala 3 will now be published to Maven [1995](https://github.com/newrelic/newrelic-java-agent/pull/1995)
* New AWS MQ attributes will be added to spans [1977](https://github.com/newrelic/newrelic-java-agent/pull/1977)
* Clarify Javadoc comments for `@Trace` API [2009](https://github.com/newrelic/newrelic-java-agent/pull/2009)

## Fixes

* Fixes a `netty-reactor` issue that was causing high memory usage [1978](https://github.com/newrelic/newrelic-java-agent/pull/1978)
* Netty instrumentation will start transactions for HTTP/2 requests [1994](https://github.com/newrelic/newrelic-java-agent/pull/1994)

## Deprecations

The following instrumentation modules are deprecated and will be removed in the next major release:

- `aws-wrap-0.7.0`
- `java.completable-future-jdk8`
- `play-2.3`
- `spring-3.0.0`
- `netty-3.4`
- `Struts v1`

## IAST

- CSEC Version bump to 1.4.1 [2010](https://github.com/newrelic/newrelic-java-agent/pull/2010)
- Changelog: https://github.com/newrelic/csec-java-agent/releases/tag/1.4.1

## Version 8.13.0
## New features and improvements

* Add attributes to AWS SQS spans that allow linking to SQS entities [1954](https://github.com/newrelic/newrelic-java-agent/pull/1954)
* Add support for Graphql 22.0+ [1912](https://github.com/newrelic/newrelic-java-agent/pull/1912)
* Add support for JSP v4 [1951](https://github.com/newrelic/newrelic-java-agent/pull/1951)
* Add instrumentation for HikariCP 2.4.0 to replace existing extension module.[1964](https://github.com/newrelic/newrelic-java-agent/pull/1964)
  * Note: If the [New Relic HikariCP incubator module](https://docs.newrelic.com/docs/apm/agents/java-agent/instrumentation/extension-additional-instrumentation-modules/#hikaricp-240) is currently in use, delete it from the new relic jar’s extension folder before upgrading to this version of the Java Agent.
* Enhance CompletableFuture instrumentation for JDK11+ [1908](https://github.com/newrelic/newrelic-java-agent/pull/1908)
* Enable RUM script injection via JSP v3 Tag library [1943](https://github.com/newrelic/newrelic-java-agent/pull/1943)
* Fetch the docker container ID for ECS Fargate instances [1952](https://github.com/newrelic/newrelic-java-agent/pull/1952)


## Fixes

* Fix R2dbc postgresql 0.9.2 instrumentation to prevent memory leaks  [1916](https://github.com/newrelic/newrelic-java-agent/pull/1916)
* Update vertx-web instrumentation to start transactions for HTTP/2 requests [1959](https://github.com/newrelic/newrelic-java-agent/pull/1959)
* Update JFR Instance Naming to display correct number of JVMs  [1928](https://github.com/newrelic/newrelic-java-agent/pull/1928)
* Close instrumentation gap for akka-http 10.2.0+ [1955](https://github.com/newrelic/newrelic-java-agent/pull/1955)
* Start transactions in the Jetty12 core server [1950](https://github.com/newrelic/newrelic-java-agent/pull/1950)
* Clean up dtTracers and externalTracers after exceptions to prevent memory leaks [1902](https://github.com/newrelic/newrelic-java-agent/pull/1902)
* Add security-related class excludes during normal class transformer creation [1918](https://github.com/newrelic/newrelic-java-agent/pull/1918)
* Add null checks to vertx 4.5.1 instrumentation [1927](https://github.com/newrelic/newrelic-java-agent/pull/1927)

## IAST

* CSEC Version bump to 1.4.0 [1956](https://github.com/newrelic/newrelic-java-agent/pull/1956)
* [Changelog](https://github.com/newrelic/csec-java-agent/releases/tag/1.4.0)

## Deprecations

- The browser footer injection APIs have been deprecated and will be removed in a future agent release. The header injection API now adds both the header and footer scripts. [1679](https://github.com/newrelic/newrelic-java-agent/pull/1679)

The following instrumentation modules are deprecated and will be removed in the next major release:

- `aws-wrap-0.7.0`
- `java.completable-future-jdk8`
- `play-2.3`
- `spring-3.0.0`
- `netty-3.4`
- `Struts v1`

## Version 8.12.0
## New features and improvements

* Add support for Java 22 [1819](https://github.com/newrelic/newrelic-java-agent/pull/1819)
* Add AI Monitoring support for AWS SDK for Java v2 Bedrock Runtime Client versions 2.20.157 and above [1837](https://github.com/newrelic/newrelic-java-agent/pull/1837)
* Enhance log forwarding to include "caused by" section [1857](https://github.com/newrelic/newrelic-java-agent/pull/1857)
* Add support for Pekko Http https://github.com/newrelic/newrelic-java-agent/pull/1850
* Add local decorating for Log4j 2 users utilizing JsonTemplateLayout [1866](https://github.com/newrelic/newrelic-java-agent/pull/1866)
* Performance improvements on SQL checks [1887](https://github.com/newrelic/newrelic-java-agent/pull/1887)



## Fixes

- Resolve various thread hopping issues with Spring Reactor call chains [1883](https://github.com/newrelic/newrelic-java-agent/pull/1883)
- Refactor the daily logfile rolling job to support all platforms [1888](https://github.com/newrelic/newrelic-java-agent/pull/1888)
- Fix Ning memory leak [1903](https://github.com/newrelic/newrelic-java-agent/pull/1903)

## IAST
Update Security Agent to Public Release version `1.3.0` [1896](https://github.com/newrelic/newrelic-java-agent/pull/1896)
- [Changes/Fixes](https://github.com/newrelic/csec-java-agent/releases/tag/1.3.0)



## Deprecations

- The browser footer injection APIs have been deprecated and will be removed in a future agent release. The header injection API now adds both the header and footer scripts. [1679](https://github.com/newrelic/newrelic-java-agent/pull/1679)

- The following instrumentation modules are deprecated and will be removed in the next major release:
  - `aws-wrap-0.7.0`
  - `java.completable-future-jdk8`
  - `play-2.3`
  - `spring-3.0.0`
  - `netty-3.4`
  - `Struts v1`


## Version 8.11.1
## New features and improvements

- Update Security Agent to Public Release version `1.2.1`

## Deprecations

- The browser footer injection APIs have been deprecated and will be removed in a future agent release. The header injection API now adds both the header and footer scripts. [1679](https://github.com/newrelic/newrelic-java-agent/pull/1679)

The following instrumentation modules are deprecated and will be removed in the next major release:

- `aws-wrap-0.7.0`
- `java.completable-future-jdk8`
- `play-2.3`
- `spring-3.0.0`
- `netty-3.4`
- `Struts v1`

## IAST

- Update Security Agent to Public Release version 1.2.1 [1870](https://github.com/newrelic/newrelic-java-agent/pull/1870)
- Changelog: https://github.com/newrelic/csec-java-agent/releases/tag/1.2.1


## Version 8.11.0
## New features and improvements

- Add HTTP/2 support for Netty 4.1.16.Final + [1815](https://github.com/newrelic/newrelic-java-agent/pull/1815)
- Support external calls inside Spring Reactor call chains [1828](https://github.com/newrelic/newrelic-java-agent/pull/1828)
- Support for Apache Pekko (i.e. the pekko-actor library). *Support for Pekko HTTP coming soon.* [1811](https://github.com/newrelic/newrelic-java-agent/pull/1811)
- Add configuration to allow the OTel SDK integration to be completely disabled [1821](https://github.com/newrelic/newrelic-java-agent/pull/1821)

  Configuration via yaml:
  ```
  opentelemetry:
    sdk: 
      autoconfigure:
        enabled: false
  ```

  Configuration via system property:
  ```
    -Dnewrelic.config.opentelemetry.sdk.autoconfigure.enabled=false
  ```
- Treat OpenTelemetry [@WithSpan](https://opentelemetry.io/docs/languages/java/automatic/annotations/#creating-spans-around-methods-with-withspan) annotation as [@Trace](https://docs.newrelic.com/docs/apm/agents/java-agent/api-guides/java-agent-api-instrument-using-annotation/#trace) in the Java Agent API  [1841](https://github.com/newrelic/newrelic-java-agent/pull/1841)

## Fixes

- Fix high CPU usage with HttpURLConnection by reverting InboundWrapper changes introduced in 8.10.0 [1840](https://github.com/newrelic/newrelic-java-agent/pull/1840)
- Prevent duplicate HTTP external calls when using the DynamoDB SDK [1827](https://github.com/newrelic/newrelic-java-agent/pull/1827)

## Deprecations

- The browser footer injection APIs have been deprecated and will be removed in a future agent release. The header injection API now adds both the header and footer scripts. [1679](https://github.com/newrelic/newrelic-java-agent/pull/1679)

The following instrumentation modules are deprecated and will be removed in the next major release:

- `aws-wrap-0.7.0`
- `java.completable-future-jdk8`
- `play-2.3`
- `spring-3.0.0`
- `netty-3.4`
- `Struts v1`

## IAST

### Changes
- Json Version bump to 1.2.0 [207](https://github.com/newrelic/csec-java-agent/pull/207)
- IAST replay header decryption due to Security Findings [207](https://github.com/newrelic/csec-java-agent/pull/207)
### Fixes
- Fix issue related to the instrumentation of the Rhino JavaScript Engine that occurred while reading the script [211](https://github.com/newrelic/csec-java-agent/pull/211)


## Version 8.10.0

:warning: CAUTION: This agent version introduced a bug that may cause significant increases in CPU and memory usage and potential deadlock if your application uses HttpUrlConnection (or any libraries that use it under the hood). This issue has been resolved in the 8.11.0 agent. Alternatively, disabling the HttpUrlConnection instrumentation would prevent the issue 
(for example `-Dnewrelic.config.class_transformer.com.newrelic.instrumentation.httpurlconnection.enabled=false`). 

PLEASE NOTE: Disabling this instrumentation will result in external calls made by the client no longer getting recorded. We strongly recommend using the latest agent versions, which include all recent code fixes and provide access to the latest platform features.

## New features and improvements

- Support for Spring Webflux 6.1.x [1761](https://github.com/newrelic/newrelic-java-agent/pull/1761)
- Support for Spring Batch v4.0+ [1792](https://github.com/newrelic/newrelic-java-agent/pull/1792)
- Scala 3 API [1772](https://github.com/newrelic/newrelic-java-agent/pull/1772)
- ZIO 1 instrumentation improvements [1739](https://github.com/newrelic/newrelic-java-agent/pull/1739)
- Support for ZIO 2 [1778](https://github.com/newrelic/newrelic-java-agent/pull/1778)

  For more information see [Scala ZIO instrumentation](https://docs.newrelic.com/docs/apm/agents/java-agent/frameworks/scala-zio)
 
- Enhanced clustered Solr JMX metrics [1812](https://github.com/newrelic/newrelic-java-agent/pull/1812)
- Add transaction GUID to Errors [1813](https://github.com/newrelic/newrelic-java-agent/pull/1813)


## Fixes

- Prevent NullPointerException when setting the user id outside of a transaction [1762](https://github.com/newrelic/newrelic-java-agent/pull/1762)
- Disallow Real Time Profiling when High Security Mode is enabled [1764](https://github.com/newrelic/newrelic-java-agent/pull/1764)
- Prevent ClassCircularityErrors in some specific circumstances [1763](https://github.com/newrelic/newrelic-java-agent/pull/1763)
- Properly removing files when log_daily is enabled [1754](https://github.com/newrelic/newrelic-java-agent/pull/1754)
- Decreased memory held by the agent when HTTP calls are made [1775](https://github.com/newrelic/newrelic-java-agent/pull/1775)
- Prevent duplicate DT headers for gRPC [1783](https://github.com/newrelic/newrelic-java-agent/pull/1783)
- Properly updating how many log messages are sent after configuration change [1784](https://github.com/newrelic/newrelic-java-agent/pull/1784)
- Prevent exceptions when reading lambda bytecode [1794](https://github.com/newrelic/newrelic-java-agent/pull/1794)
- Reduce interval for JDBC caches [1809](https://github.com/newrelic/newrelic-java-agent/pull/1809)


## Deprecations

-The browser footer injection APIs have been deprecated and will be removed in a future agent release. The header injection API now adds both the header and footer scripts. [1679](https://github.com/newrelic/newrelic-java-agent/pull/1679)

The following instrumentation modules are deprecated and will be removed in the next major release:

- `aws-wrap-0.7.0`
- `java.completable-future-jdk8`
- `play-2.3`
- `spring-3.0.0`
- `netty-3.4`
- `Struts v1`


## IAST
### Changes

- Ning Async HTTP client Support: The security agent now also supports com.ning:async-http-client 1.0.0 and above [152](https://github.com/newrelic/csec-java-agent/pull/152), [118](https://github.com/newrelic/csec-java-agent/pull/118), [116](https://github.com/newrelic/csec-java-agent/pull/116)
- Jersey Support: The security agent now also supports Jersey 2.0 and above [150](https://github.com/newrelic/csec-java-agent/pull/150), [149](https://github.com/newrelic/csec-java-agent/pull/149)
- Mule Support: The security agent now also supports Mule server version 3.6 to 3.9.x [144](https://github.com/newrelic/csec-java-agent/pull/144), [143](https://github.com/newrelic/csec-java-agent/pull/143)
- Jetty v12 Support: The security agent now also support Jetty version 12 and above [106](https://github.com/newrelic/csec-java-agent/pull/106)
- Lettuce Support: The security agent now also supports Lettuce 4.4.0.Final and above [125](https://github.com/newrelic/csec-java-agent/pull/125)

### Fixes

- Extract Server Configuration to resolve IAST localhost connection with application for Wildfly server [192](https://github.com/newrelic/csec-java-agent/pull/192)
- Trustboundary events now will have list of string as parameter schema


## Version 8.9.1
## Fixes

- Check `HttpHost` instance for null prior to dereferencing it when certain execute() methods are called [1722](https://github.com/newrelic/newrelic-java-agent/pull/1722)
- Do an `instanceof` check in the `complete()` method prior to class cast  [1719](https://github.com/newrelic/newrelic-java-agent/pull/1719)
- Null check on the response object prior to trying to report an external call [1719](https://github.com/newrelic/newrelic-java-agent/pull/1719)

## Deprecations

- The browser footer injection APIs have been deprecated and will be removed in a future agent release. The header injection API now adds both the header and footer scripts. [1679](https://github.com/newrelic/newrelic-java-agent/pull/1679)

The following instrumentation modules are deprecated and will be removed in the next major release:

- `aws-wrap-0.7.0`
- `java.completable-future-jdk8`
- `play-2.3`
- `spring-3.0.0`
- `netty-3.4`
- `Struts v1`

## Version 8.9.0
## New features and improvements

- Instrumentation for Spring Webclient 5/6 now captures http status code and http status message [1658](https://github.com/newrelic/newrelic-java-agent/pull/1658)
- Add status code to `grpc-1.40.0` client instrumentation  [1673](https://github.com/newrelic/newrelic-java-agent/pull/1673)
- Add config to set the size limit of attributes on custom events (i.e. `newrelic.config.custom_insights_events.max_attribute_value`). Default size is `255` characters and the max is `4095`. [1683](https://github.com/newrelic/newrelic-java-agent/pull/1683)
- Add Spring instrumentation modules to support proper transaction naming (route + HTTP method) of traditional annotated spring controllers as well as controllers that inherit annotations from interfaces, super classes or custom annotations. Note that because the new instrumentation can change transaction names, enabling this "enhanced transaction naming" is gated by the `newrelic.config.class_transformer.enhanced_spring_transaction_naming` agent configuration option, which is `false` by default. Thanks to @mgr32 for their help with validating the naming changes. [1675](https://github.com/newrelic/newrelic-java-agent/pull/1675)
- Add instrumentation for Vert.x 4.5.x web client and futures [1704](https://github.com/newrelic/newrelic-java-agent/pull/1704)

## Fixes

- Remove erroneous printing of stack trace in `SlowTransactionManager` [1684](https://github.com/newrelic/newrelic-java-agent/pull/1684)
- Convert the `ProcessPointCut` over to a weaver instrumentation module to better handle cases where it is used in a multi-threaded environment. [1685](https://github.com/newrelic/newrelic-java-agent/pull/1685)

## Removals

- Remove support for setting agent config with rarely used lower-case, dotted environment variable names (e.g. `newrelic.config.labels`). Customers relying on lower-case, dotted environment variables should switch to the standard upper-case, underscore names (e.g. `NEW_RELIC_CONFIG_LABELS`). There are no changes to documented system property behavior (via `newrelic.config.`, server-side config, YAML, or standard environment variable (via `NEW_RELIC_`). [1598](https://github.com/newrelic/newrelic-java-agent/pull/1598)

## Deprecations

- The browser footer injection APIs have been deprecated and will be removed in a future agent release. The header injection API now adds both the header and footer scripts. [1679](https://github.com/newrelic/newrelic-java-agent/pull/1679)

The following instrumentation modules are deprecated and will be removed in the next major release:

- `aws-wrap-0.7.0`
- `java.completable-future-jdk8`
- `play-2.3`
- `spring-3.0.0`
- `netty-3.4`
- `Struts v1`

## IAST
- Update Security Agent to Public Release version `1.1.0` [1710](https://github.com/newrelic/newrelic-java-agent/pull/1710)
- Changelog: https://github.com/newrelic/csec-java-agent/releases/tag/1.1.0

## Version 8.8.1
## Fixes

* Fixed a `NullPointerException` when working with Synthetics headers [1690](https://github.com/newrelic/newrelic-java-agent/pull/1690)

## Deprecations

The following instrumentation modules are deprecated and will be removed in the next major release:

- `aws-wrap-0.7.0`
- `java.completable-future-jdk8`
- `play-2.3`
- `spring-3.0.0`
- `netty-3.4`
- `Struts v1`


## Version 8.8.0
## New features and improvements

* Add support for Jetty 12, including Jetty’s implementation of the Jakarta EE 8, 9, and 10 specs. [1621](https://github.com/newrelic/newrelic-java-agent/pull/1621)
* Add support for Vert.x versions 4.0.0 through 4.4.x [1588](https://github.com/newrelic/newrelic-java-agent/pull/1588)
* Add instrumentation for graphql-java 21 [1454](https://github.com/newrelic/newrelic-java-agent/pull/1565)
* Instrument r2dbc-postgresql 0.9.2 till latest [1413](https://github.com/newrelic/newrelic-java-agent/pull/1556) 
* Reintroduce the legacy HTTP Attributes that were removed in *v8.0.0* to support customers with alerts and dashboards that require them [1671](https://github.com/newrelic/newrelic-java-agent/pull/1671)
  The attributes are:
  * `httpResponseCode`
  * `httpResponseMessage`
  * `response.status`
  * `response.statusMessage`

  Attribute reporting is configurable via the following means.

  YAML:
  ```
  attributes:
    http_attribute_mode: both
  ```

  System property:
  ```properties
  -Dnewrelic.config.attributes.http_attribute_mode=both
  ```

  Environment variable:
  ```properties
  NEW_RELIC_ATTRIBUTES_HTTP_ATTRIBUTE=both 
  ```

  The configuration options are:
  * `standard` : The agent will send new standard attributes. This configuration is recommended but requires that any alerts or dashboards using attributes be updated to use these new attributes. This setting will reduce the amount of ingest used for attribute reporting.
  * `legacy` : The agent will send the legacy attributes referenced above. Customers with alerts or dashboard requiring these attributes can continue to be used as-is.  This setting will reduce the amount of ingest used for attribute reporting.
  * `both` : This is the default configuration, the agent will send BOTH legacy AND standard HTTP attributes. This configuration was intended to support customers that are unable to modify their alerts or dashboards but this configuration will increase data ingest.

* Add an interface for our error API. Our error API can now be called via the code `NewRelic.getAgent().getErrorApi()` [1577](https://github.com/newrelic/newrelic-java-agent/pull/1579)
* Add log4j2 JsonLayout support and support log4j2 till latest. [1545](https://github.com/newrelic/newrelic-java-agent/pull/1559)
* Add httpstatus in the external segment for Spring Webclient [1610](https://github.com/newrelic/newrelic-java-agent/pull/1610)
* Enable slow transaction detection by default and bump the threshold to 10 minutes [1629](https://github.com/newrelic/newrelic-java-agent/pull/1629)
* Add support for string formatting with JBoss Logging. [1650](https://github.com/newrelic/newrelic-java-agent/pull/1650) 
* Add logic to remove specific classes from being excluded from being weaved if the IAST security feature is enabled. [1453](https://github.com/newrelic/newrelic-java-agent/pull/1453)

  The affected classes belong in the following formats:
  * `^java/security/.*` 
  * `^javax/crypto/.*` These are crypto classes which can cause class circularity errors if they get too far along in the class transformer.
  * `^net/sf/saxon.*` 

  If you wish to re-include these excluded rules, you can do so via the following means.

  YAML:
  ```yaml
    class_transformer:
      excludes: ^javax/crypto/.*,^java/security/.*,^net/sf/saxon.*
  ```

  System property:
  ```properties
  -Dnewrelic.config.class_transformer.excludes=^javax/crypto/.*,^java/security/.*,^net/sf/saxon.*
  ```

  Environment variable:
  ```properties
  NEW_RELIC_CLASS_TRANSFORMER_EXCLUDES=^javax/crypto/.*,^java/security/.*,^net/sf/saxon.*
  ```

* Prevent license_key value from being written to the agent logs when using debug and/or audit_mode logging [1653](https://github.com/newrelic/newrelic-java-agent/pull/1653)

#### IAST 

* The IAST feature now also supports Async HTTP client version 2 and above [142](https://github.com/newrelic/csec-java-agent/pull/142)
* Added support for Sun Net HTTP Server [142](https://github.com/newrelic/csec-java-agent/pull/142)
* JSON version bump to 1.1.1 [142](https://github.com/newrelic/csec-java-agent/pull/142)
* Add critical error logging via LogMessage event [142](https://github.com/newrelic/csec-java-agent/pull/142)

## Fixes

* Fix transaction naming in Spring controllers with a CGLIB proxy. Transactions now use the actual class name as opposed to the proxied class name.  [1574](https://github.com/newrelic/newrelic-java-agent/pull/1575)
* Fix a `NullPointerException` caused by ServletContext in servlet instrumentation modules. [1636](https://github.com/newrelic/newrelic-java-agent/pull/1636)
* Fix a memory leak caused by Lettuce instrumentation. Duplicate code for  transaction linking has been removed from the Lettuce instrumentation and is handled by netty-reactor instead. [1608](https://github.com/newrelic/newrelic-java-agent/pull/1608)
* Fix a bug where invalidating a license key causes a memory leak. Reconnection tasks are now capped in the event of a `LicenseException`.   [1606](https://github.com/newrelic/newrelic-java-agent/pull/1606)
* Fix a `NullPointerException` caused by RPMServiceManager [1604](https://github.com/newrelic/newrelic-java-agent/pull/1604)
* Add a workaround for a memory leak that may occur in rare scenarios with instrumentation using the legacy async API in the Java Agent (which async servlets and Jetty Continuations use). [1555](https://github.com/newrelic/newrelic-java-agent/pull/1555)

  The option can be configured via the following means:

  Agent config file (this will update dynamically if the config file is changed)
  ```yaml
  common: &default_settings
    legacy_async_api_skip_suspend: true
  ```

  System Property
  ```properties
  -Dnewrelic.config.legacy_async_api_skip_suspend=true
  ```

  Environment Variable
  ```properties
  NEW_RELIC_LEGACY_ASYNC_API_SKIP_SUSPEND=true
  ```

#### IAST

* DynamoDB v2 issue: missing attribute values for conditionCheck method in case of transactWriteItems operation on DynamoDB [142](https://github.com/newrelic/csec-java-agent/pull/142)

* Fixed an Insecure cookie attack vulnerability.  [142](https://github.com/newrelic/csec-java-agent/pull/142)
* Never print LicenseKey [142](https://github.com/newrelic/csec-java-agent/pull/142)

## Deprecations

The following instrumentation modules are deprecated and will be removed in the next major release:

- `aws-wrap-0.7.0`
- `java.completable-future-jdk8`
- `play-2.3`
- `spring-3.0.0`
- `netty-3.4`
- `Struts v1`

**Full Changelog**: https://github.com/newrelic/newrelic-java-agent/compare/v8.7.0...v8.8.0


## Version 8.7.0
## New features and improvements

* Adds support for Java 21 [1546](https://github.com/newrelic/newrelic-java-agent/pull/1546)
* Add experimental config option to run the agent with unsupported java versions [1480](https://github.com/newrelic/newrelic-java-agent/pull/1480)
* Add intrinsic attribute thread.id to spans to allow for faceting queries by thread ID [1513](https://github.com/newrelic/newrelic-java-agent/pull/1513)
* Include stack traces in client spans [1507](https://github.com/newrelic/newrelic-java-agent/pull/1507)
* Adds support for getting the containerId from a docker container with Linux cgroup v2. [1529](https://github.com/newrelic/newrelic-java-agent/pull/1529)
* Add database and external span attributes to correlate to metric data in accordance with Open Telemetry specs. Certain old attributes are removed. [1525](https://github.com/newrelic/newrelic-java-agent/pull/1525)

  #### New attributes:
  * `db.system`
  * `db.operation`
  * `db.collection`
  * `server.address`
  * `server.port`
 
  #### Removed attributes:
  * `component`
  * `peer.hostname`
* Add slow transaction detection which can be configured. It is disabled by default. [1542](https://github.com/newrelic/newrelic-java-agent/pull/1542)
E.g:
  ```yaml
  slow_transactions:
    enabled: true
    threshold: 1000 # The threshold is measured in milliseconds
  ```
*  Add instrumentation for r2dbc postgresql 0.9.2 to 0.9.x [1410](https://github.com/newrelic/newrelic-java-agent/pull/1410)
* Security Agent: Add new configuration to enable/disable low priority instrumentation `security.low-priority-instrumentation.enabled` for the CSEC agent. Default value is false. [1515](https://github.com/newrelic/newrelic-java-agent/pull/1515)
* Security Agent: Cassandra DB v3.0+ Support: The Security agent now supports Cassandra DB version 3.0 and above [122](https://github.com/newrelic/csec-java-agent/pull/122)
* Security Agent: HttpClient v5.0+ Support: The Security agent now also supports HttpClient version 5.0 and above [122](https://github.com/newrelic/csec-java-agent/pull/122)
* Security Agent: Support for std-out logging [122](https://github.com/newrelic/csec-java-agent/pull/122) 
* Security Agent: Added feature for Daily log rollover [122](https://github.com/newrelic/csec-java-agent/pull/122)
* Security Agent: Support for logger config: log_file_count and log_limit_in_kbytes [122](https://github.com/newrelic/csec-java-agent/pull/122)
* Security Agent: Relocating all our instrumentation packages under the package `com.newrelic.agent.security.instrumentation.*`  [122](https://github.com/newrelic/csec-java-agent/pull/122) 


## Fixes

* Fixed a bug where a ClassCircularityError was thrown by Sonarqube9.9 [1522](https://github.com/newrelic/newrelic-java-agent/pull/1522)
* Fix a bug where the Java agent fails to detect `spring-security-oauth2-client.jar` [1462](https://github.com/newrelic/newrelic-java-agent/pull/1462)
* Fix a bug where Spring 6/ Spring Boot3 does not report underlying exception/stacktrace when a @RestControllerAdvice class is used [1538](https://github.com/newrelic/newrelic-java-agent/pull/1538)
* Fix HttpUrlConnection instrumentation so segment timing is accurate [1537](https://github.com/newrelic/newrelic-java-agent/pull/1537)
* Fixes a bug in Spring 6 instrumentation where transactions are incorrectly named in certain scenarios. [1544](https://github.com/newrelic/newrelic-java-agent/pull/1544)
Such include: 
  * "built-in" controllers that don't have `@RestController`-like annotations, e.g. /actuator/health (see [Actuator endpoints](https://docs.spring.io/spring-boot/docs/current/reference/htmlsingle/#actuator.endpoints))
  * custom controllers that don't use `@RestController `directly (e.g. using custom annotations)
  * requests returning 401s / 404s
* Add a fix for JBoss EAP / Wildfly where if customers are using the J2EE/Jakarta Management API, the application fails to startup. [1549](https://github.com/newrelic/newrelic-java-agent/pull/1549) 
  This is done by adding the system property `com.newrelic.jboss.jsr77.fix` and setting it to `true`. 
  E.g. 
  ```
  -Dcom.newrelic.jboss.jsr77.fix=true
  ``` 
  Customers using JBoss EAP 7.4+ or Wildfly 23+ will need to manually configure the `io.undertow.servlet` module and add 
  `java.management` as a dependency. 
  This translates to doing the following steps: 
  1. Opening the file `modules/system/layers/base/io/undertow/servlet/main/module.xml` 
  2. Adding the XML element `<module name="java.management"/>` inside the body of the `<dependencies>` tag
  
  Here is what the configured XML file may look like:
  ```xml
  <module name="io.undertow.servlet" xmlns="urn:jboss:module:1.9">
      <resources>
          <resource-root path="undertow-servlet-2.2.5.Final-redhat-00001.jar"/>
      </resources>

      <dependencies>
          <module name="javax.annotation.api"/>
          <module name="sun.jdk"/>
          <module name="javax.servlet.api"/>
          <module name="javax.servlet.jsp.api"/>
          <module name="javax.servlet.jstl.api"/>
          <module name="org.jboss.logging"/>
          <module name="io.undertow.core"/>
          <module name="org.jboss.xnio"/>
          <module name="jdk.unsupported"/>
          <module name="java.management"/>
      </dependencies>
  </module>
  ```
* Resolve missing class exception on Scala instrumentation [1528](https://github.com/newrelic/newrelic-java-agent/pull/1528)
* Security Agent: Fixed ClassNotFoundException for IOStreamHelper class with Glassfish [122](https://github.com/newrelic/csec-java-agent/pull/122) 

## Security

* Update agent dependency commons-codec to v1.13 [1548](https://github.com/newrelic/newrelic-java-agent/pull/1548)
* Update JFR daemon to `1.11.1`. This upgrade updates the underlying OkHttp dependency to version `4.12.0` [1561](https://github.com/newrelic/newrelic-java-agent/pull/1561)


## Deprecations

The following instrumentation modules will be removed in the next major release:
- `aws-wrap-0.7.0`
- `java.completable-future-jdk8`
- `play-2.3`
- `spring-3.0.0`
- `netty-3.4`
- `Struts v1`


## Version 8.6.0
## New features and improvements
- Support latest Wildfly [#1373](https://github.com/newrelic/newrelic-java-agent/issues/1373)

- Support latest JBoss EAP [#1336](https://github.com/newrelic/newrelic-java-agent/issues/1336)

- Spring Cache instrumentation [#1458](https://github.com/newrelic/newrelic-java-agent/issues/1458)

This new instrumentation module allows you to see how your caches are performing. It provides hit/miss metrics as well as clear and evict.
Search "Metrics Explorer" for the new metrics:
```
Cache/Spring/<cache-provider>/<cache-name>/hits
Cache/Spring/<cache-provider>/<cache-name>/misses
Cache/Spring/<cache-provider>/<cache-name>/clear
Cache/Spring/<cache-provider>/<cache-name>/evict
```

- Kafka client node metrics [#1338](https://github.com/newrelic/newrelic-java-agent/issues/1338)

This is a new instrumentation for Kafka clients. It provides metrics similar to the existing instrumentation module, but this provides them by node/topic, whereas the existing one only uses topic. This module is disabled by default, check its documentation for more information.

- Kafka client config events [#1338](https://github.com/newrelic/newrelic-java-agent/issues/1338)

This new instrumentation module sends the Kafka configuration as events periodically.

- Improved Struts 2 instrumentation [#1457](https://github.com/newrelic/newrelic-java-agent/issues/1457)

The Struts 2 instrumentation has been refactored to use a newer instrumentation technique, which allows it to be disabled.

- Improved code-level metrics for Servlets. [#1394](https://github.com/newrelic/newrelic-java-agent/issues/1394)
- Security Agent: Support for Apache log4j 3.0.0-alpha1.
- Security Agent: Support for Commons.jxpath.
- Security Agent: Add agent monitoring details and matrix to health check.
- Security Agent: Limiting the supported version range for Jetty.

## Fixes

- Fixed a bug in the Spring instrumentation when OpenFeign was used. [#1197](https://github.com/newrelic/newrelic-java-agent/issues/1197)
- Fixed a bug where utility classes were not weaved. [#1073](https://github.com/newrelic/newrelic-java-agent/issues/1073)
- Fixed a bug where the agent would not properly send its dependencies. [#1340](https://github.com/newrelic/newrelic-java-agent/issues/1340)
- Security Agent: Issue with HealthChecking having empty process stats issue


## Deprecations

- `aws-wrap-0.7.0`
- `java.completable-future-jdk8`
- `play-2.3`
- `spring-3.0.0`
- `netty-3.4`
- `Struts v1`
  
## Version 8.5.0
## New features and improvements
- Kafka Connect instrumentation: Adds [metrics](https://docs.newrelic.com/docs/apm/agents/java-agent/instrumentation/java-agent-instrument-kafka-message-queues/#view-kafka-metrics) and [transaction tracing](https://docs.newrelic.com/docs/apm/agents/java-agent/instrumentation/java-agent-instrument-kafka-message-queues/#collect-kafka-connect-transactions) for version 2.0.0+ [#1324](https://github.com/newrelic/newrelic-java-agent/pull/1324)
- Kafka: Added metrics to understand the relationship between consumers, producers, topics and nodes [#1223](https://github.com/newrelic/newrelic-java-agent/pull/1223)
- IAST: Limiting the supported version range for Apache log4j due to the new version release of Apache log4j on 21 June 2023 [#80](https://github.com/newrelic/csec-java-agent/pull/80/files)
- IAST: Support for indication what all API-IDs are scanned or being scanned [#80](https://github.com/newrelic/csec-java-agent/pull/80/files)
- All existing instrumnetation now supports Jakarta 10 EE

## Fixes
- Implement the getStatus() method in the NRWrapper class for version 5 and 6 of Servlet instrumentation [#1315](https://github.com/newrelic/newrelic-java-agent/pull/1315/files)

## Deprecations
- `aws-wrap-0.7.0`
- `java.completable-future-jdk8`
- `play-2.3`
- `spring-3.0.0`
- `netty-3.4`
- Struts v1 and v2 (legacy pointcut instrumentation)

**Full Changelog**: https://github.com/newrelic/newrelic-java-agent/compare/v8.4.0...v8.5.0

## Version 8.4.0
### New features and improvements

- Added a public preview of the [Interactive Application Security Testing](https://docs.newrelic.com/docs/iast/use-iast/) (IAST) mode of the [New Relic Security agent](https://github.com/newrelic/csec-java-agent). [1224](https://github.com/newrelic/newrelic-java-agent/pull/1224)

## Version 8.3.0
### New features and improvements

- Batch Payloads and Compression for Infinite Tracing: Enhanced performance by providing option to enable payload compression and batching for Infinite Tracing [1146](https://github.com/newrelic/newrelic-java-agent/pull/1146)

- HttpClient v5.0+ Support: The Java agent now supports HttpClient version 5.0 and above [1252](https://github.com/newrelic/newrelic-java-agent/pull/1252).

- On-the-fly Class Retransformation: Classes with Trace annotation are now retransformed upon attach, enhancing instrumentation flexibility [1147](https://github.com/newrelic/newrelic-java-agent/pull/1147)

- Enhanced Logging for Cats Effect 2: Log Cats Effect 2 instrumentation at Finest log level [1173](https://github.com/newrelic/newrelic-java-agent/pull/1173).

- High Security Mode disables user tracking
  [1261](https://github.com/newrelic/newrelic-java-agent/pull/1261)

- Selective RollingFileAppender Usage: The RollingFileAppender is now only used when log_limit_in_kbytes is greater than 0, improving logging efficiency [1228](https://github.com/newrelic/newrelic-java-agent/pull/1228)

### Fixes

- Fixed Cats Effect 2 Logging: Addressed issues with Cats Effect 2 logging for better reliability [1269](https://github.com/newrelic/newrelic-java-agent/pull/1269)

**Full Changelog**: https://github.com/newrelic/newrelic-java-agent/compare/v8.2.0...v8.3.0


## Version 8.2.0 
### New features and improvements

- Added support for Java 20  https://github.com/newrelic/newrelic-java-agent/pull/1226

### Fixes

- Prevented a NullPointerException from the lettuce instrumentation https://github.com/newrelic/newrelic-java-agent/pull/1204 

- Fix failure with browser agent auto injection for tomcat versions 8.5.87+ and 9.0.74+ https://github.com/newrelic/newrelic-java-agent/pull/1225 

**Full Changelog**: https://github.com/newrelic/newrelic-java-agent/compare/v8.1.0...v8.2.0

## Version 8.1.0 
### New features and improvements

- Added support for Webflux 6 [1181](https://github.com/newrelic/newrelic-java-agent/pull/1181)

- Added support for Spring JMS 6 [1088](https://github.com/newrelic/newrelic-java-agent/issues/1088)

- Added support for Mongodb Reactive Streams [1164](https://github.com/newrelic/newrelic-java-agent/pull/1164)

- Added support for Kafka Streams [1170](https://github.com/newrelic/newrelic-java-agent/pull/1170)

  Support for Kafka Streams comes in two flavors, metrics and spans. Metrics are enabled by default, while spans are disabled by default. To enable spans add the following to your _newrelic.yml_ configuration under the common stanza:
```
common:
  class_transformer:
    kafka-streams-spans:
      enabled: true
```

- Error fingerprint - supply your own errors inbox group names [1195](https://github.com/newrelic/newrelic-java-agent/pull/1195)

  Are your error occurrences grouped poorly? Set your own error fingerprint via a callback function. A new public API method has been added that will accept a user defined proc. The proc will be invoked for each noticed error and whenever it returns a string, that string will be used as the error group name for the error and will take precedence over any server-side grouping that takes place with the New Relic errors inbox. This gives users much greater control over the grouping of their errors. For more information check our [API: Error Grouping](https://docs.newrelic.com/docs/apm/agents/java-agent/api-guides/java-agent-api-register-error-group-callback-to-set-fingerprint/) and [APM: Group errors tab](https://docs.newrelic.com/docs/errors-inbox/apm-tab/) pages.

- User tracking [1188](https://github.com/newrelic/newrelic-java-agent/pull/1188)

  You can now see the number of users impacted by an error group. Identify the end user with a new public API method that will accept a string representation of a user id and associate that user id with the current transaction. Transactions and errors will then have a new `enduser.id` agent attribute associated with them. This will allow agent users to tag transactions and errors as belonging to given user ids in support of greater filtering and alerting capabilities. For more information check the [Newrelic.setUserId ](https://newrelic.github.io/java-agent-api/javadoc/com/newrelic/api/agent/NewRelic.html#setUserName(java.lang.String) documentation and the [Track users impacted with errors inbox](https://docs.newrelic.com/docs/errors-inbox/error-users-impacted/) page.

- Invoking `token.link()` outside a transaction will instrument that method to start an async transaction [1140](https://github.com/newrelic/newrelic-java-agent/pull/1140)

- The Kafka clients instrumentation has new metrics to list the nodes: `MessageBroker/Kafka/Nodes/&lt;node>` [1130](https://github.com/newrelic/newrelic-java-agent/pull/1130)



### Fixes

- Fix ClassCircularityError when agent attaches [1137](https://github.com/newrelic/newrelic-java-agent/pull/1137)
- Fix NullPointerException thrown when calling `addCustomAttributes` [1115](https://github.com/newrelic/newrelic-java-agent/issues/1115)
- Make sure `TokenAndRefCount.token` is never null [1149](https://github.com/newrelic/newrelic-java-agent/issues/1149)
- Using a time based cache to store database connection data to prevent a memory leak when instrumenting MySQL client with replication [1114](https://github.com/newrelic/newrelic-java-agent/pull/1114)
- Decreased the number of threads used in the HttpUrlConnection instrumentation [1145](https://github.com/newrelic/newrelic-java-agent/pull/1145)
- Fix an issue when HttpUrlConnection is used with the legacy cross application tracing [1142](https://github.com/newrelic/newrelic-java-agent/issues/1142)
- Performance improvement in Netty’s RequestWrapper [1163](https://github.com/newrelic/newrelic-java-agent/pull/1163)
- Gracefully shutdown the agent if it encounters issues on startup [1136](https://github.com/newrelic/newrelic-java-agent/pull/1136)
- Fix WeavedMethod and InstrumentedMethod annotations when applied to constructors.  [1153](https://github.com/newrelic/newrelic-java-agent/issues/1153)
- Performance improvements when using Tomcat [1131](https://github.com/newrelic/newrelic-java-agent/pull/1131)
- Fixed a bug that caused the agent to not report some exceptions [1176](https://github.com/newrelic/newrelic-java-agent/pull/1176)
- Updated DockerData to increase the number of container IDs detected [1178](https://github.com/newrelic/newrelic-java-agent/pull/1178)
- Reduce the number of threads used in Kafka clients instrumentation [1056](https://github.com/newrelic/newrelic-java-agent/issues/1056)
- Grammar changes [1175](https://github.com/newrelic/newrelic-java-agent/pull/1175) and [1190](https://github.com/newrelic/newrelic-java-agent/pull/1190)

**Full Changelog**: https://github.com/newrelic/newrelic-java-agent/compare/v8.0.1...v8.1.0


## Version 8.0.1 (2023-02-23)

### Fixes
- Various fixes to the HttpUrlConnection instrumentation. See the [README](https://github.com/newrelic/newrelic-java-agent/tree/main/instrumentation/httpurlconnection#readme) for full details https://github.com/newrelic/newrelic-java-agent/pull/1145
- Ensure that `TokenAndRefCount.token` is never null https://github.com/newrelic/newrelic-java-agent/pull/1148
- Correct a possible NullPointerException being thrown when calling addCustomAttributes https://github.com/newrelic/newrelic-java-agent/pull/1141
- Fix ClassCircularityError when agent attaches https://github.com/newrelic/newrelic-java-agent/pull/1139

**Full Changelog**: https://github.com/newrelic/newrelic-java-agent/compare/v8.0.0...v8.0.1

## Version 8.0.0 (2023-01-26)

### Important
This release includes a change to the `HttpURLConnection` instrumentation that creates a `TimerTask` to help ensure complete externals reporting. Under some circumstances this may result in a large number of threads being created, which may exhaust the maximum allocated to the JVM, causing it to stop. This issue has been fixed in the 8.0.1 release and it is highly recommended that you update to this version of the Java agent.

### New features and improvements
- Added support for Slick 3.4.0 on Scala 2.13 https://github.com/newrelic/newrelic-java-agent/pull/1072
- Added support for Embedded Tomcat JMX https://github.com/newrelic/newrelic-java-agent/pull/1039
- Updated the Java agent’s `snakeyaml` dependency to 1.33 https://github.com/newrelic/newrelic-java-agent/pull/1077
- Added tracer debug logging, which will appear when `-Dnewrelic.config.log_level=finest`
  and `-Dnewrelic.debug=true` are set https://github.com/newrelic/newrelic-java-agent/pull/1066
- Improved logging when using the `recordCustomEvent` API now includes event type, key and value https://github.com/newrelic/newrelic-java-agent/pull/1083
- Added Log4j1 instrumentation to support auto log forwarding https://github.com/newrelic/newrelic-java-agent/pull/1097
- Added JBoss Logging instrumentation to support auto log forwarding https://github.com/newrelic/newrelic-java-agent/pull/1126
- [Real-time profiling for Java using JFR metrics](https://docs.newrelic.com/docs/apm/agents/java-agent/features/real-time-profiling-java-using-jfr-metrics/) can now be dynamically enabled/disabled via agent configuration https://github.com/newrelic/newrelic-java-agent/pull/1124

### Fixes
- Removed leading slash in JCache metric names https://github.com/newrelic/newrelic-java-agent/pull/1112
- Fixed a bug that was preventing Log4j2 metrics from getting disabled properly https://github.com/newrelic/newrelic-java-agent/pull/1068
- Added a missing delimiter in `POSTGRES_DIALECT_PATTERN` https://github.com/newrelic/newrelic-java-agent/pull/1050
- Fixed a `ClassCastException` in GraphQL 16/17 https://github.com/newrelic/newrelic-java-agent/pull/1082
- Refactored `HttpURLConnection` instrumentation to fix several bugs that were affecting external calls and distributed traces https://github.com/newrelic/newrelic-java-agent/pull/1102
- Refactored `grpc-1.40.0` instrumentation to ensure that tokens were properly being linked across threads https://github.com/newrelic/newrelic-java-agent/pull/1105
- Fixed a bug that was causing transactions to fail to link when the Spring Webclient would timeout and emit a `ReadTimeoutException` https://github.com/newrelic/newrelic-java-agent/pull/1109

### Removals
The following previously deprecated instrumentation modules were removed:
- `cassandra-datastax-2.1.2`
- `httpclient-3.0`
- `jdbc-embedded-derby-10.2.1.6`
- `jdbc-embedded-derby-10.10.1.1`
- `jetty-7`
- `jetty-7.6`
- `jetty-9`
- `jetty-9.0.4`
- `jetty-9.1`
- `mongodb-2.12`
- `mongodb-2.14`
- `mongodb-3.0`
- `okhttp-3.0.0`
- `okhttp-3.4.0`
- `okhttp-3.5.0`

The previously deprecated `httpResponseCode`, `response.status` and `response.statusMessage` transaction/span attributes were removed. These have been replaced by `http.statusCode` and `http.statusText`. If you have any custom dashboards or alerts that query the `httpResponseCode`, `response.status`, and `response.statusMessage` attributes then they will need to be updated to instead use `http.statusCode` and `http.statusText`.

## Version 7.11.1 (2022-11-15)

### New features and improvements

### Fixes
* Fix bug with log4j2 metrics https://github.com/newrelic/newrelic-java-agent/pull/1068
* Adds a previously missing delimiter in POSTGRES_DIALECT_PATTERN "|" https://github.com/newrelic/newrelic-java-agent/pull/1050
* Update snakeyaml lib to v1.33 security patch https://github.com/newrelic/newrelic-java-agent/pull/1077

### Deprecation notice
The following instrumentation modules have been deprecated for removal:
- cassandra-datastax-2.1.2
- httpclient-3.0
- jdbc-embedded-derby-10.10.1.1
- jetty-7
- jetty-7.6
- jetty-9
- jetty-9.0.4
- jetty-9.1
- mongodb-2.12
- mongodb-2.14
- mongodb-3.0
- okhttp-3.0.0
- okhttp-3.4.0
- okhttp-3.5.0

The httpResponseCode, response.status and response.statusMessage transaction/span attributes are deprecated and will be removed in a future release. These have been replaced by http.statusCode and http.statusText.

**Full Changelog**: https://github.com/newrelic/newrelic-java-agent/compare/v7.11.0...v7.11.1

## Version 7.11.0 (2022-10-27)

### New features and improvements

* Support Java 19 [1022](https://github.com/newrelic/newrelic-java-agent/pull/1022)
* Support Play 2.8.16+ [981](https://github.com/newrelic/newrelic-java-agent/pull/981)
* Support ojdbc8 v21.1.0.0+ [1042](https://github.com/newrelic/newrelic-java-agent/pull/1042)
* Support Semeru/OpenJ9 JVMs [993](https://github.com/newrelic/newrelic-java-agent/pull/993)
* Support log forwarding for java.util.logging (JUL) [1049](https://github.com/newrelic/newrelic-java-agent/pull/1049)

#### Support forwarding log context data [866](https://github.com/newrelic/newrelic-java-agent/pull/866)
The agent can now forward data in Mapped Diagnostic Context (MDC, logback/slf4j) and ThreadContext (log4j2) as attributes when forwarding log records. When the feature is enabled, these attributes will be added to the log records with a `context.` prefix. For details on how to enable this feature see the documentation for [context_data](https://docs.newrelic.com/docs/apm/agents/java-agent/configuration/java-agent-configuration-config-file/#logging-context-data).

#### Custom Event Limit Increase  [1036](https://github.com/newrelic/newrelic-java-agent/pull/1036)
  This version increases the default limit of custom events from 10,000 events per minute to 30,000 events per minute. In the scenario that custom events were being limited, this change will allow more custom events to be sent to New Relic. There is also a new configurable maximum limit of 100,000 events per minute. To change the limits, see the documentation for [max_samples_stored](https://docs.newrelic.com/docs/apm/agents/java-agent/configuration/java-agent-configuration-config-file/#Custom_Events). To learn more about the change and how to determine if custom events are being dropped, see our Explorers Hub post.

#### Code-level metrics on by default [1037](https://github.com/newrelic/newrelic-java-agent/pull/1037)
  The code-level metrics functionality introduced with agent 7.10 is now enabled by default. This feature will cause an increase in the consumption of data. The amount depends on the application. To disable code-level metrics, see instructions on our [code-level metrics documentation](https://docs.newrelic.com/docs/apm/agents/java-agent/configuration/java-agent-configuration-config-file#code-level-metrics).

### Fixes
* Prevent an exception from being thrown in the Jedis instrumentation [1011](https://github.com/newrelic/newrelic-java-agent/pull/1011)
* Improvement on Http4s transactions [1006](https://github.com/newrelic/newrelic-java-agent/pull/1006)
* Fix noticeError API not verifying whether errors were expected [1014](https://github.com/newrelic/newrelic-java-agent/pull/1014)
* Add operation for Lettuce queries to clusters [1031](https://github.com/newrelic/newrelic-java-agent/pull/1031)
* Fix exception when building up the agent jar from a clean repo [1048](https://github.com/newrelic/newrelic-java-agent/pull/1048)
* Better error handling for code-level metrics [1021](https://github.com/newrelic/newrelic-java-agent/pull/1021) [1051](https://github.com/newrelic/newrelic-java-agent/pull/1051)
* Fix HttpUrlConnection spans not terminating on exception [1053](https://github.com/newrelic/newrelic-java-agent/pull/1053)

### Deprecation notice
The following instrumentation modules are being deprecated for removal:
* cassandra-datastax-2.1.2
* httpclient-3.0
* jdbc-embedded-derby-10.10.1.1
* jetty-7
* jetty-7.6
* jetty-9
* jetty-9.0.4
* jetty-9.1
* mongodb-2.12
* mongodb-2.14
* mongodb-3.0
* okhttp-3.0.0
* okhttp-3.4.0
* okhttp-3.5.0

The httpResponseCode, response.status and response.statusMessage transaction/span attributes are deprecated and will be removed in a future release. These have been replaced by http.statusCode and http.statusText 513

**Full Changelog**: https://github.com/newrelic/newrelic-java-agent/compare/v7.10.0...v7.11.0


## Version 7.10.0 (2022-09-13)

### New Features and Improvements

#### Added the following Jakarta EE 9/9.1 compatible instrumentation:

Jetty 11
Tomcat 10
Enterprise Java Beans 4.0
Jakarta RS/WS
Jersey 3+
Jersey Client 3
JSP 3
Servlet 5 & 6
Jakarata.xml
JMS 3
Glassfish 6.0
Open Liberty 21.0.0.12+

#### Code level metrics

For traced methods in automatic instrumentation or from @Trace annotations, the agent is now capable of reporting metrics with method-level granularity. When the new functionality is enabled, the agent will associate source-code-related metadata with some metrics. Then, when the corresponding Java class file that defines the methods is loaded up in a [New Relic CodeStream](https://www.codestream.com/)-powered IDE, [the four golden signals](https://sre.google/sre-book/monitoring-distributed-systems/) for each method will be presented to the developer directly.

#### Agent log forwarding now adds the following attributes to log events for the log4j2 and logback1.2 frameworks:

thread.name
thread.id
logger.name
logger.fqcn
error.class
error.stack
error.message

### Fixes
Fixed an issue with Distributed Tracing headers not being added on external requests made with the HttpUrlConnection client

### Support statement
New Relic recommends that you upgrade the agent regularly to ensure that you're getting the latest features and performance benefits. Additionally, older releases will no longer be supported when they reach [end-of-life](https://docs.newrelic.com/docs/using-new-relic/cross-product-functions/install-configure/notification-changes-new-relic-saas-features-distributed-software/).

**Full Changelog**: https://github.com/newrelic/newrelic-java-agent/compare/v7.9.0...v7.10.0

## Version 7.9.0 (2022-08-28)

### New features and improvements
* Where applicable, existing instrumentation has been tested and verified as compatible with Jakarta EE 8. [900](https://github.com/newrelic/newrelic-java-agent/pull/900)
* Add new instrumentation to support Jetty 10. [936](https://github.com/newrelic/newrelic-java-agent/pull/936)
* Update to jfr-daemon 1.9.0 to address [CVE-2020-29582](https://github.com/advisories/GHSA-cqj8-47ch-rvvq) and improve CPU overhead. [937](https://github.com/newrelic/newrelic-java-agent/pull/937)
* Add support to pass a boolean environment variable `NEWRELIC_DEBUG` where setting it to `true` activates the debug configuration. [890](https://github.com/newrelic/newrelic-java-agent/pull/890)
* Improved performance by internally replacing regex replace with iterative char replace (thanks to @zowens for this contribution) [933](https://github.com/newrelic/newrelic-java-agent/pull/933)

### Fixes
* Update the `httpurlconnection` instrumentation to use newer distributed tracing APIs so that spans are correctly marked as external calls in distributed traces and contain the expected `http.*` attributes. [885](https://github.com/newrelic/newrelic-java-agent/pull/885)
* Illegal Access Exception is no longer thrown from apps using NR agent with scala 2.12 and Java 11. [876](https://github.com/newrelic/newrelic-java-agent/pull/876)

### Support statement
New Relic recommends that you upgrade the agent regularly to ensure that you're getting the latest features and performance benefits. Additionally, older releases will no longer be supported when they reach [end-of-life](https://docs.newrelic.com/docs/using-new-relic/cross-product-functions/install-configure/notification-changes-new-relic-saas-features-distributed-software/).

## Version 7.8.0 (2022-06-16)

### New features and improvements
* Updated the agent to use caffeine 2.9.3 [832](https://github.com/newrelic/newrelic-java-agent/pull/832)
* Refactored the `log.level` attribute name on LogEvents to instead be `level` [858](https://github.com/newrelic/newrelic-java-agent/pull/858)
* Kafka instrumentation - supports metrics for kafka-clients versions 3.x. [860](https://github.com/newrelic/newrelic-java-agent/pull/860) and [865](https://github.com/newrelic/newrelic-java-agent/pull/865)
* Update to jfr-daemon 1.8.0 [869](https://github.com/newrelic/newrelic-java-agent/pull/869)
* Lettuce instrumentation - supports lettuce-core 4.3 up to 6.x.  Please remove any other (experimental/incubating) lettuce extensions or else Redis database metrics could be doubled. [872](https://github.com/newrelic/newrelic-java-agent/pull/872)

### Fixes
* Fixed CQLParser `getOperationAndTableName` exception handling. Exceptions are now handled within the `CQLParser`. [857](https://github.com/newrelic/newrelic-java-agent/pull/857)
* Removed akka-http-core bindAndHandle instrumentation to resolve scenarios where duplicated transactions could result [850](https://github.com/newrelic/newrelic-java-agent/pull/850) (see [Scala Akka HTTP core instrumentation](https://docs.newrelic.com/docs/apm/agents/java-agent/frameworks/scala-akka-http-core/) for more details)

### Support statement:

* New Relic recommends that you upgrade the agent regularly to ensure that you're getting the latest features and performance benefits. Additionally, older releases will no longer be supported when they reach [end-of-life](https://docs.newrelic.com/docs/using-new-relic/cross-product-functions/install-configure/notification-changes-new-relic-saas-features-distributed-software/).


## Version 7.7.0 (2022-05-03)

### New features and improvements

* Supports Java 18 [813](https://github.com/newrelic/newrelic-java-agent/pull/813)
* APM logs in context. Automatic application log forwarding is now enabled by default. This version of the agent will automatically send enriched application logs to New Relic. To learn more about about this feature see [here](/docs/logs/logs-context/java-configure-logs-context-all), and additional configuration options are available [here](/docs/apm/agents/java-agent/configuration/java-agent-configuration-config-file/#Logs-in-Context). To learn about how to toggle log ingestion on or off by account see [here](/docs/logs/logs-context/disable-automatic-logging). [817](https://github.com/newrelic/newrelic-java-agent/pull/817)
* Added instrumentation support for the Postgres, MySQL, Oracle & MSSQL R2DBC connectors [810](https://github.com/newrelic/newrelic-java-agent/pull/810) [816](https://github.com/newrelic/newrelic-java-agent/pull/816) [829](https://github.com/newrelic/newrelic-java-agent/pull/829) [828](https://github.com/newrelic/newrelic-java-agent/pull/828)

### Fixes

* Patches a security issue related to an older version of jszip that is included in the Java agent API Javadoc jar [820](https://github.com/newrelic/newrelic-java-agent/pull/820)

### Support statement:

* New Relic recommends that you upgrade the agent regularly to ensure that you're getting the latest features and performance benefits. Additionally, older releases will no longer be supported when they reach [end-of-life](https://docs.newrelic.com/docs/using-new-relic/cross-product-functions/install-configure/notification-changes-new-relic-saas-features-distributed-software/).


## Version 7.6.0 (2022-04-04)

### New features and improvements
* Added built-in agent support for Logs in Context (log4j 2.6+ and Logback 1.1+). Read more about this capability on our [Logs in Context feature page](https://docs.newrelic.com/docs/logs/logs-context/java-configure-logs-context-all/) [718](https://github.com/newrelic/newrelic-java-agent/pull/718)
* Added instrumentation support for the MariaDB & H2 R2DBC connectors [799](https://github.com/newrelic/newrelic-java-agent/pull/799) [724](https://github.com/newrelic/newrelic-java-agent/pull/724)
* Updated agent support for Jedis 4.0.0+ [698](https://github.com/newrelic/newrelic-java-agent/pull/698)
* Updated agent support for Cassandra dataStax 4+ [690](https://github.com/newrelic/newrelic-java-agent/pull/690)

### Fixes
* Guard against intermittent null pointer exceptions [707](https://github.com/newrelic/newrelic-java-agent/pull/707)
* Support CSP nonce parameter for RUM header and footer [591](https://github.com/newrelic/newrelic-java-agent/pull/591)
* Fixed an issue with auto app naming and distributed tracing transactions [566](https://github.com/newrelic/newrelic-java-agent/pull/566)
* Increased maximum `TransactionError` message size [581](https://github.com/newrelic/newrelic-java-agent/issues/581)
* The `httpResponseCode`, `response.status` and `response.statusMessage` transaction/span attributes are deprecated and will be removed in a future release. These have been replaced by `http.statusCode` and `http.statusText` [513](https://github.com/newrelic/newrelic-java-agent/pull/513):

### Support statement:
* New Relic recommends that you upgrade the agent regularly to ensure that you're getting the latest features and
  performance benefits. Additionally, older releases will no longer be supported when they reach
  [end-of-life](https://docs.newrelic.com/docs/using-new-relic/cross-product-functions/install-configure/notification-changes-new-relic-saas-features-distributed-software/).


## Version 7.5.0 (2022-01-12)

## New features and improvements

* Update to jfr-daemon 1.7.0 - fixes a memory leak condition by cleaning up copies of JFR recordings. Also updated to use version 0.13.1 of the telemetry-sdk [638](https://github.com/newrelic/newrelic-java-agent/pull/638)
* Update HTTP response code attribute names. This will add `http.statusCode` and `http.statusText` to spans and transactions [513](https://github.com/newrelic/newrelic-java-agent/pull/513)
* Provide support for Datastax/Cassandra WrappedStatments. [525](https://github.com/newrelic/newrelic-java-agent/pull/525)
* Add instrumentation for gRPC 1.40.0+ (thanks to [fcaylus](https://github.com/fcaylus) for this contribution) [518](https://github.com/newrelic/newrelic-java-agent/pull/518)
* Add suppressed exceptions to ThrowableError.stackTrace (thanks to [dkarlinsky](https://github.com/dkarlinsky) for this contribution)  [405](https://github.com/newrelic/newrelic-java-agent/pull/405)
* Add Scala instrumentation and Scala API for Monix Tasks [543](https://github.com/newrelic/newrelic-java-agent/pull/543)
* Add instrumentation for Mongo async/reactivestreams drivers versions 3.4.x to 4.1.x [609](https://github.com/newrelic/newrelic-java-agent/pull/609)
* Scala Cats Effect 3 - modified the API to support passing the transaction by implicit reference, rather than using ThreadLocal variables [578](https://github.com/newrelic/newrelic-java-agent/pull/578)
* Add Instrumentation for Play WS 2.6.0 under Scala 2.13 [594](https://github.com/newrelic/newrelic-java-agent/pull/594)
* Agent optimization: change String.replaceAll in favor of Pattern.compile (thanks to [brunolellis](https://github.com/brunolellis) for this contribution) [592](https://github.com/newrelic/newrelic-java-agent/pull/592)

## Fixes
* Upgrade log4j-core version to 2.17.1 to address security vulnerability [CVE-2021-44832](https://cve.mitre.org/cgi-bin/cvename.cgi?name=CVE-2021-44832) [625](https://github.com/newrelic/newrelic-java-agent/pull/625)
* Enhancements for Spring WebFlux and Reactor Netty instrumentation to address gaps in instrumentation. Also includes support for upgraded Spring Security configurations [538](https://github.com/newrelic/newrelic-java-agent/pull/538)
* Update Async-Http-Client library version to 2.0.35 to address security vulnerability [CVE-2017-14063](https://cve.mitre.org/cgi-bin/cvename.cgi?name=CVE-2017-14063)  [577](https://github.com/newrelic/newrelic-java-agent/pull/577)
* Handle null pointer exceptions in hostname lookup [587](https://github.com/newrelic/newrelic-java-agent/pull/587)
* Properly expire tokens used in CompletableFuture instrumentation to reduce memory usage and prevent telemetry reporting delays [634](https://github.com/newrelic/newrelic-java-agent/pull/634)
* Add additional exception handling to catch ConnectionPoolTimeoutException errors, which may lead to an unrecoverable agent state [637](https://github.com/newrelic/newrelic-java-agent/pull/637)
* Resolve Solr FilterCache Memory Leak [613](https://github.com/newrelic/newrelic-java-agent/pull/613)
* Reintroduce MongoDB sync instrumentation (erroneously removed in a prior release while async support was added) [635](https://github.com/newrelic/newrelic-java-agent/pull/635)
* Fix Sql obfuscation so that it applies correctly to queries with certain formatting [632](https://github.com/newrelic/newrelic-java-agent/pull/632)
* Agent configuration `expected_status_codes` is not honored when a transaction exception is encountered [565](https://github.com/newrelic/newrelic-java-agent/pull/565)
* Scala Cats Effect - ensure Http4s transaction tracer is created on request run. This resolves some invalid tracer states that were causing null pointer exceptions [530](https://github.com/newrelic/newrelic-java-agent/pull/530)
* Fix Akka HTTP bindFlow [555](https://github.com/newrelic/newrelic-java-agent/pull/555)
* Address Caffeine cache causing memory leak and OOM condition  [593](https://github.com/newrelic/newrelic-java-agent/pull/593)

### Support statement:
* New Relic recommends that you upgrade the agent regularly to ensure that you're getting the latest features and
  performance benefits. Additionally, older releases will no longer be supported when they reach
  [end-of-life](https://docs.newrelic.com/docs/using-new-relic/cross-product-functions/install-configure/notification-changes-new-relic-saas-features-distributed-software/).

## Version 7.4.0 (2021-10-28)

### New features and improvements

* Support for Java 17 [#433](https://github.com/newrelic/newrelic-java-agent/pull/433)

* Distributed Tracing is on by Default and deprecates Cross Application Tracing [#486](https://github.com/newrelic/newrelic-java-agent/pull/486)
  - Increases the default maximum number of samples stored for Span Events from 1000 to 2000.
  - The maximum number of samples stored for Span Events can be configured via the max_samples_stored configuration in the newrelic.yml.
  ```
  span_events:
    max_samples_stored: 2000
  ```
  **Notice:** This feature will cause an increase in the consumption of data. The amount depends on the application. This feature can be disabled by adding the following to the agent yaml config nested under the common stanza:
  ```
  distributed_tracing:
    enabled: false
  ```

* Auto-instrumentation Support for GraphQL-Java 17.0+ [#487](https://github.com/newrelic/newrelic-java-agent/pull/487)
* This version tested agent support for the ARM64/Graviton2 platform


### Fixes
The existing MongoDB sync client instrumentation was incorrectly applying when MongoDB reactive or async client was being used, which could lead to segment timeouts and long transaction response times. [#476](https://github.com/newrelic/newrelic-java-agent/pull/476)

### Deprecations/Removed Features
Cross Application Tracing is now deprecated, and disabled by default. To continue using it, enable it with `cross_application_tracer.enabled = true` and `distributed_tracing.enabled = false`.

### Support statement:
* New Relic recommends that you upgrade the agent regularly to ensure that you're getting the latest features and
  performance benefits. Additionally, older releases will no longer be supported when they reach
  [end-of-life](https://docs.newrelic.com/docs/using-new-relic/cross-product-functions/install-configure/notification-changes-new-relic-saas-features-distributed-software/).


## Version 7.3.0 (2021-9-30)

### New features and improvements

* Support for [Java 16](https://github.com/newrelic/newrelic-java-agent/pull/366)

* Auto-instrumentation support for [java.net.http.HttpClient](https://github.com/newrelic/newrelic-java-agent/pull/251) 

* Migrate the Agent’s caching library from Guava to [Caffeine](https://github.com/newrelic/newrelic-java-agent/pull/295)
  * [Caffeine provides an in-memory cache](https://github.com/ben-manes/caffeine#cache) using a Google Guava inspired API. The improvements draw on the author’s experience designing Guava's cache and `ConcurrentLinkedHashMap`.
  * We expect this change to provide improvement in cases where we saw thread contention and deadlocks attributable to the Guava library.
 
### Fixes
* Removed support for the [anorm-2.0 instrumentation module](https://github.com/newrelic/newrelic-java-agent/pull/426)
  * The artifacts that this module instrumented are no longer available.

### Support statement:
* New Relic recommends that you upgrade the agent regularly to ensure that you're getting the latest features and
  performance benefits. Additionally, older releases will no longer be supported when they reach
  [end-of-life](https://docs.newrelic.com/docs/using-new-relic/cross-product-functions/install-configure/notification-changes-new-relic-saas-features-distributed-software/).


## Version 7.2.0 (2021-9-9)

### New features and improvements

* Scala Library Instrumentation [#362](https://github.com/newrelic/newrelic-java-agent/pull/362) and [#363](https://github.com/newrelic/newrelic-java-agent/pull/363)
  * STTP versions 2 & 3  Akka-HTTP, HTTP4s and STTP core backends
  * Cats-effect v2
  * ZIO v1
  * HTTP4s client & server v0.21
  * Play 2.3-2.8
  * Akka-HTTP v10.1 & v10.2
  * For more information, see [Scala instrumentation](https://docs.newrelic.com/docs/agents/java-agent/frameworks/scala-installation-java/).

* Scala API support (see PRs above)
  * Scala APIs provided for explicit instrumentation of several of above libraries in case auto-instrumentation is not desired
  * Cats-effect v2
  * ZIO v1
  
* AWS v2 DynamoDB Instrumentation [#343](https://github.com/newrelic/newrelic-java-agent/pull/343)
  * Synchronous and asynchronous AWS v2 APIs are auto-instrumented similarly to v1 APIs
  * For more information, see [Add support for AWS SDK 2 DynamoDB sync/async clients](https://github.com/newrelic/newrelic-java-agent/issues/246)
  
* GraphQL 16 Instrumentation [#396](https://github.com/newrelic/newrelic-java-agent/pull/396)
  * Create meaningful transaction names
  * Create meaningful spans
  * Reporting GraphQL errors
  * For more information, see [GraphQL for Java](https://github.com/newrelic/newrelic-java-agent/issues/356)

* JFR feature causing excessive overhead when enabled [JFR #203](https://github.com/newrelic/newrelic-jfr-core/issues/203)
  * Refactored code to use less memory.

### Fixes
The existing MongoDB instrumentation was partially applying when MongoDB Reactive Streams is being used.

* Disable weaving package when MongoDB 4.x+ reactive driver detected [#341](https://github.com/newrelic/newrelic-java-agent/pull/341)
  * For more information, see [Spring Reactive DB Drivers - MongoDB Support](https://github.com/newrelic/newrelic-java-agent/issues/198)
  
### Support statement:
* New Relic recommends that you upgrade the agent regularly to ensure that you're getting the latest features and
  performance benefits. Additionally, older releases will no longer be supported when they reach
  [end-of-life](/docs/using-new-relic/cross-product-functions/install-configure/notification-changes-new-relic-saas-features-distributed-software/).

## Version 7.1.1 (2021-7-15)

 Due to overhead caused in some applications [Real-time profiling for Java using JFR metrics](https://docs.newrelic.com/docs/agents/java-agent/features/real-time-profiling-java-using-jfr-metrics/)
is now disabled by default.

It can be enabled following the instructions [here](#enabling-jfr).


## Version 7.1.0 (2021-7-7)

### Known issue
Some customers saw increased overhead when Real-time profiling is enabled.
See instructions to disable Real-time profiling in the [notice](#disabling-jfr) below.

### New features and improvements:

* Java instrumentation by XML new properties [#288](https://github.com/newrelic/newrelic-java-agent/pull/288)
  * traceLambda - to trace lambdas inside a method
  * traceByReturnType - to trace all methods in a class that return a given type

  These are compatible with Java and Scala. For more information, see
  [Java instrumentation by XML](https://docs.newrelic.com/docs/agents/java-agent/custom-instrumentation/java-instrumentation-xml/).


* Scala APIs [#254](https://github.com/newrelic/newrelic-java-agent/pull/254)

  New artifacts allow Scala code to be instrumented using a fluent Scala API
  instead of the Java annotations. There are specific artifacts for versions
  2.10, 2.11, 2.12, 2.13 of Scala. Scala 3.0 users can use the 2.13 artifact.

  For more information, see
  [Scala instrumentation](https://docs.newrelic.com/docs/agents/java-agent/frameworks/scala-installation-java/).


* Real-time profiling for Java using JFR metrics  [#333](https://github.com/newrelic/newrelic-java-agent/pull/333)

  [Real-time profiling for Java using JFR metrics](https://docs.newrelic.com/docs/agents/java-agent/features/real-time-profiling-java-using-jfr-metrics/)
  is now enabled by default.

  **Notice:** this feature will cause an increase in the consumption of data.
  The amount depends on the application. <a id="disabling-jfr"></a> It can be disabled by adding the
  following to the agent yaml config nested under the `common` stanza:
  
  ```
    jfr:
      enabled: false
  ```
  For more information, see
  [JFR core README](https://github.com/newrelic/newrelic-jfr-core/blob/main/README.md).

## Version 7.0.1 (2021-6-15)

### Fixes

* Fixes an issue where the agent would break OkHttp versions 3.X and lower. [#324](https://github.com/newrelic/newrelic-java-agent/issues/324)


## Version 7.0.0 (2021-6-9)

### New features and improvements:

* Real-time profiling for Java using JFR metrics  
  [Real-time profiling for Java using JFR metrics](https://docs.newrelic.com/docs/agents/java-agent/features/real-time-profiling-java-using-jfr-metrics/) is now fully integrated into the Java agent. See the [JFR core README](https://github.com/newrelic/newrelic-jfr-core/blob/main/README.md) for additional details.
  
  <a id="enabling-jfr"></a>
  This feature requires a supported version of Java (Java 8 (specifically version `8u262`+) or Java 11+) and is currently disabled by default. To enable it set the following in your yaml (indented 2 spaces under the common stanza).

    ```
      jfr:
        enabled: true
    ```
    
    **Notice:** If you were previously using the [jfr-daemon jar](https://github.com/newrelic/newrelic-jfr-core) as an agent extension or standalone process you should remove that option to avoid potential conflicts with the JFR service that is now built into the agent.

* Not compatible with Java 7  
  In order to continue to innovate and efficiently provide new capabilities to our customers who run on the JVM, this and future agent versions are not compatible with Java 7. If you are running Java 7, you may continue to use Java agent 6.5.0 or lower. For details, see this topic on the [Explorers Hub](https://discuss.newrelic.com/t/important-upcoming-changes-to-capabilities-across-synthetics-apm-java-php-infrastructure-mobile-agents-health-maps-statsd-and-legacy-dashboards/147982).

* Adds support for akka http with Scala 2.13 [#271](https://github.com/newrelic/newrelic-java-agent/pull/271)

* Class annotation to trace lambda methods [#274](https://github.com/newrelic/newrelic-java-agent/pull/274)

* Class annotation to trace methods by return type [#275](https://github.com/newrelic/newrelic-java-agent/pull/275)

### Fixes:

* Fixes an issue that could cause multiple versions of `akka-http-core` instrumentation to apply at the same time. [#208](https://github.com/newrelic/newrelic-java-agent/pull/208)

* The agent will now log dropped events at `FINE` instead of `WARN` to decrease verbosity. [#296](https://github.com/newrelic/newrelic-java-agent/pull/296)

* Fixes Javadoc comments that incorrectly stated that, when calling the `noticeError` API multiple times, the first error would be reported when in fact it is the last error that is reported. [#313](https://github.com/newrelic/newrelic-java-agent/pull/313)

### Support statement:

New Relic recommends that you upgrade the agent regularly to ensure that you're getting the latest features and performance benefits. Additionally, older releases will no longer be supported when they reach [end-of-life](https://docs.newrelic.com/docs/using-new-relic/cross-product-functions/install-configure/notification-changes-new-relic-saas-features-distributed-software/).

## Version 6.5.0 (2021-4-26)

### New Features and Improvements:
* The agent no longer bundles SSL certificates with it and the `use_private_ssl` option that configured the agent to use
  the previously bundled certificates has been removed. By default, the agent will use the SSL truststore provided by 
  the JVM unless it is explicitly configured to use a different truststore with the ca_bundle_path option. See
  [Configuring your SSL certificates](https://docs.newrelic.com/docs/agents/java-agent/configuration/configuring-your-ssl-certificates/)
  for more details.
  ([#245](https://github.com/newrelic/newrelic-java-agent/pull/245))

### Fixes:
* Fixes an issue that could cause incorrect transaction naming when using JAX-RS sub-resources.
  ([#234](https://github.com/newrelic/newrelic-java-agent/pull/234))
* Reactor Netty instrumentation improvements and fixes.
  ([#237](https://github.com/newrelic/newrelic-java-agent/pull/237),
  [#239](https://github.com/newrelic/newrelic-java-agent/pull/239),
  [#243](https://github.com/newrelic/newrelic-java-agent/pull/243))

### Deprecation Notice

* Java 7 compatibility deprecation

In order to continue to innovate and efficiently provide new capabilities to our customers who run on the JVM, Java 7 
support has been deprecated and this will be the last version of the agent compatible with it.

If you are running Java 7, you may continue to use Java agent 6.5.0 or lower.

For more information, see the [Explorers Hub post](https://discuss.newrelic.com/t/important-upcoming-changes-to-capabilities-across-synthetics-apm-java-php-infrastructure-mobile-agents-health-maps-statsd-and-legacy-dashboards/147982).

### Support statement:
* New Relic recommends that you upgrade the agent regularly to ensure that you're getting the latest features and
  performance benefits. Additionally, older releases will no longer be supported when they reach
  [end-of-life](https://docs.newrelic.com/docs/using-new-relic/cross-product-functions/install-configure/notification-changes-new-relic-saas-features-distributed-software/).

## Version 6.4.0 (2021-1-27)

### New Features and Improvements:
* Spring Webflux/Netty Reactor instrumentation improvements for enhanced tracing across asynchronous thread hops
([#174](https://github.com/newrelic/newrelic-java-agent/pull/174), [#190](https://github.com/newrelic/newrelic-java-agent/pull/190),
[#195](https://github.com/newrelic/newrelic-java-agent/pull/195)).
* Infinite tracing will now utilize a backoff sequence on retries. ([#180](https://github.com/newrelic/newrelic-java-agent/pull/180))
* New distributed tracing APIs have been added to better support general use cases for
propagating distributed tracing headers. In particular the new APIs provide enhanced support for [W3C Trace Context](https://www.w3.org/TR/trace-context/) but
are flexible enough to support other header protocols. Previous distributed tracing APIs have been deprecated and are subject to removal in a
future agent release. See [documentation here](https://docs.newrelic.com/docs/agents/java-agent/api-guides/guide-using-java-agent-api#trace-calls).
([#188](https://github.com/newrelic/newrelic-java-agent/pull/188))
  * [`Transaction.insertDistributedTraceHeaders(Headers)`](https://newrelic.github.io/java-agent-api/javadoc/com/newrelic/api/agent/Transaction.html#insertDistributedTraceHeaders(com.newrelic.api.agent.Headers))
is used to create and insert distributed tracing headers (both newrelic and W3C Trace Context) into a `Headers` data structure.
  * [`Transaction.acceptDistributedTraceHeaders(TransportType, Headers)`](https://newrelic.github.io/java-agent-api/javadoc/com/newrelic/api/agent/Transaction.html#acceptDistributedTraceHeaders(com.newrelic.api.agent.TransportType,com.newrelic.api.agent.Headers))
  is used to accept the distributed tracing headers sent from the calling service and link these services together in a distributed trace.

### Fixes:
* Updated the Java agent’s snakeyaml dependency to 1.27. ([#182](https://github.com/newrelic/newrelic-java-agent/pull/182))
* In some environments the jar collector service could lead to high CPU utilization at application startup.
The agent now provides a configurable rate limiter, with a reasonable default, for processing jars detected in the application’s environment.
See [documentation here](https://docs.newrelic.com/docs/agents/java-agent/configuration/java-agent-configuration-config-file#jar-collector).
([#183](https://github.com/newrelic/newrelic-java-agent/pull/183))

### Support statement:
* New Relic recommends that you upgrade the agent regularly to ensure that you're getting the latest features and
  performance benefits. Additionally, older releases will no longer be supported when they reach
  [end-of-life](https://docs.newrelic.com/docs/using-new-relic/cross-product-functions/install-configure/notification-changes-new-relic-saas-features-distributed-software/).

## Version 6.3.0 (2020-12-17)

### New Features and Improvements:
* [Adds support for Spring Webflux 5.3.+](https://github.com/newrelic/newrelic-java-agent/pull/121).
* [Adds configuration for ignoring netty reactor errors](https://github.com/newrelic/newrelic-java-agent/pull/130). The relevant configuration property is `reactor-netty.errors.enabled`. Error reporting is enabled by default.
* Adds support for [Scala 2.13](https://github.com/newrelic/newrelic-java-agent/pull/109), including [Akka Http](https://github.com/newrelic/newrelic-java-agent/pull/149) and [Play](https://github.com/newrelic/newrelic-java-agent/pull/94). Thank you [junder31](https://github.com/junder31) for these contributions.

### Fixes:
* The netty-4.0.8 instrumentation would [sometimes not start a Transaction on `channelRead`](https://github.com/newrelic/newrelic-java-agent/pull/148), potentially affecting instrumentation dependent on it including: Spring, Akka and Play.
* Updates the Java agent’s [Apache HttpClient dependency to 5.13](https://github.com/newrelic/newrelic-java-agent/pull/145).
* Spring Webclient could report the [wrong URL when multiple HTTP calls to several URLs occurred in parallel](https://github.com/newrelic/newrelic-java-agent/pull/129). Thank you [veklov](https://github.com/veklov) for contributing this fix.

### Support statement:
* New Relic recommends that you upgrade the agent regularly to ensure that you're getting the latest features and
  performance benefits. Additionally, older releases will no longer be supported when they reach
  [end-of-life](https://docs.newrelic.com/docs/using-new-relic/cross-product-functions/install-configure/notification-changes-new-relic-saas-features-distributed-software/).

## Version 6.2.1 (2020-11-17)
[Fixes an issue where Spring-Webflux applications with endpoints returning no or empty content could become unresponsive](https://github.com/newrelic/newrelic-java-agent/pull/115)

## Version 6.2.0 (2020-11-10)

### New Features and Improvements:
* **Support for Real Time Profiling of your JVMs.** The agent can now run in parallel with the JFR Daemon to provide Realtime Profiling of your JVMs using Java Flight Recorder! Read more about it in our [blog](https://blog.newrelic.com/product-news/real-time-java-profiling/) and  [documentation](https://docs.newrelic.com/docs/agents/java-agent/features/real-time-profiling-java-using-jfr-metrics).
* [The agent now supports parsing cgroup ids that do not contain `docker-`](https://github.com/newrelic/newrelic-java-agent/pull/87). Previously, the agent only supported docker cgroup ids that contained `docker-` in them, such as `1:cpu:/system.slice/docker-12345abcde.scope`. The agent now supports parsing cgroup ids such as `1:cpu:/system.slice/crio-12345abcde.scope`.
* [Adds support for Akka Http Core 10.2.0](https://github.com/newrelic/newrelic-java-agent/pull/90). Thank you [jobicarter](https://github.com/jobicarter) for reporting this issue.
* [Adds support for gRPC 1.30.0](https://github.com/newrelic/newrelic-java-agent/pull/92). Thank you [jef](https://github.com/jef) for submitting this request and trying it out.
* [Adds support for `map` and `flatmap` async external calls in spring webflux framework](https://github.com/newrelic/newrelic-java-agent/pull/93).  Previously the agent didn’t support client calls that occurred within the `map` or `flatmap` methods within the spring webflux framework. External calls such as `serviceB` and `serviceC` in the example below would not get reported to New Relic:
```
    return serviceA.getData()
                .map(service -> Response.builder().service(service).build())
                .flatMap(serviceB::getData)
                .flatMap(serviceC::getData)
                .doOnNext(this::saveResponse);
```
* [Adds support for Play 2.16.3](https://github.com/newrelic/newrelic-java-agent/pull/97). Many thanks to [junder31](https://github.com/junder31) for this contribution.

### Fixes:
* [Prevents the agent from logging a timeout exception when using New Relic Edge with Infinite Tracing but the agent hasn’t sent spans in a while](https://github.com/newrelic/newrelic-java-agent/pull/76).
* [Prevents the agent from logging a socket exception when trying to retrieve cloud provider information in a non-cloud environment](https://github.com/newrelic/newrelic-java-agent/pull/80).
* [Adds New Relic EU certifications](https://github.com/newrelic/newrelic-java-agent/pull/89) if [`ca_bundle_path` is specified](https://docs.newrelic.com/docs/agents/java-agent/configuration/configuring-your-ssl-certificates).
This fix also came with the reintroduction of the `use_private_ssl` config, which can be set to add our agent certs to the truststore.

### Support statement:
* New Relic recommends that you upgrade the agent regularly to ensure that you're getting the latest features and
  performance benefits. Additionally, older releases will no longer be supported when they reach
  [end-of-life](https://docs.newrelic.com/docs/using-new-relic/cross-product-functions/install-configure/notification-changes-new-relic-saas-features-distributed-software/).

## Version 6.1.0 (2020-09-30)
* Support for Java 15
* [Ability to add attributes to segments](https://github.com/newrelic/newrelic-java-agent/pull/67)
* `Newrelic.addCustomParameter()` API [now supports boolean values](https://github.com/newrelic/newrelic-java-agent/pull/70)
* [Fix a config issue](https://github.com/newrelic/newrelic-java-agent/pull/39) where the agent would try to read environment
variables using system-property syntax. It will now log the correct syntax and ignore the incorrect config
* [The Java agent now includes the newrelic.com SSL certificate](https://github.com/newrelic/newrelic-java-agent/pull/54).
In previous agent versions, applications using a custom Truststore would have to provide their certificate or use the
`use_private_ssl` configuration which was removed in 6.0.0.
* [Fixed an issue](https://github.com/newrelic/newrelic-java-agent/pull/65) where applications could fail to start due to the agent attempting to access the JMX MBean server before it was initialized.

## Version 6.0.0 (2020-08-26)
* Fix for [asynchronous jar file collection](https://github.com/newrelic/newrelic-java-agent/pull/20).  Collection
of modules will no longer block the initial first harvest.
* Support for [okhttp 4.4](https://github.com/newrelic/newrelic-java-agent/pull/16) instrumentation.
* Fix for `reactor-netty` [verifier versions](https://github.com/newrelic/newrelic-java-agent/pull/15)
* [Improve reconnect behavior](https://github.com/newrelic/newrelic-java-agent/pull/14) by *not* pinning to preconnected collector host instance.
* Fix race condition around [connection pool exhaustion](https://github.com/newrelic/newrelic-java-agent/pull/14) by separating pool timeout from connection timeout. 
* Register an [MBean](https://github.com/newrelic/newrelic-java-agent/pull/28) to expose the agent linking metadata.

## Version 5.14.0 (2020-07-27)

Final closed-source release.  
See [the external release notes](https://docs.newrelic.com/docs/release-notes/agent-release-notes/java-release-notes/java-agent-5140).
