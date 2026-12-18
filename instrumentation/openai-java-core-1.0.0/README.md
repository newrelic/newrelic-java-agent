# OpenAI Java SDK Instrumentation

## About

Instruments invocations of LLMs made by the official [OpenAI Java SDK](https://github.com/openai/openai-java).

Coverage includes chat completions and embeddings, in both synchronous and asynchronous (`CompletableFuture`) variants, with streaming support for chat completions.

## Support

### Supported Versions

* `com.openai:openai-java-core` — `[1.0.0, 5.0.0)`
* Java 8 or later (matches the SDK's own `targetCompatibility = 1.8` baseline)

### Supported Clients/APIs

| API | Sync | Async | Streaming (sync) | Streaming (async) |
|---|---|---|---|---|
| Chat completions | `ChatCompletionService.create` | `ChatCompletionServiceAsync.create` | `ChatCompletionService.createStreaming` | `ChatCompletionServiceAsync.createStreaming` |
| Embeddings | `EmbeddingService.create` | `EmbeddingServiceAsync.create` | n/a | n/a |

## Involved Pieces

### LLM Events

The instrumentation emits the following AI Monitoring events:

* `LlmEmbedding` — captures data specific to the creation of an embedding.
* `LlmChatCompletionSummary` — high-level data about the creation of a chat completion including request, response,
  and call information. Streaming chat completions emit exactly one summary per stream, after the stream completes.
* `LlmChatCompletionMessage` — one event per message (sent and received) on a chat completion call, including those
  created by the user, assistant, and system.

These events are custom events sent via the public `recordCustomEvent` API and currently contribute to the
Custom Insights Events limits:

```yaml
  custom_insights_events:
    max_samples_stored: 100000
```

### Attributes

#### Agent Attributes

An `llm: true` agent attribute is set on every transaction event in which one of the supported OpenAI methods is
invoked.

#### LLM Event Attributes

LLM event attributes follow the same configuration and size limits as `custom_insights_events`, with two notable
exceptions — these attributes are not truncated:

* `content`
* `input`

This preserves the full input and output content so that token usage can be calculated on the backend when needed.

#### Custom LLM Attributes

Custom attributes added by users via the `addCustomParameter` API that are prefixed with `llm.` are
automatically copied onto `LlmEvent`s. Calls to `addCustomParameter` must occur **before** invoking the OpenAI SDK
for the attributes to be picked up.

`llm.conversation_id` has special meaning in the UI and can be used to group LLM messages into conversations.

#### Summary Event Usage Attributes

When complete usage data is available on a chat completion response, the following attributes are set on
`LlmChatCompletionSummary`:

* `response.usage.prompt_tokens`
* `response.usage.completion_tokens`
* `response.usage.total_tokens`

These three attributes are added **all-or-nothing**. If any are missing, none are added and the system falls back
to the callback or backend tokenization.

#### Streaming caveat

For streaming chat completions, OpenAI only includes usage on the final chunk when the request opts in via
`stream_options.include_usage = true`. Without that flag, the streaming summary will not carry response usage
attributes; the callback path is used if registered.

### Metrics

When inside an active transaction, a named span/segment is created for each LLM call:

`Llm/{operation_type}/{vendor_name}/{function_name}`

* `operation_type`: `completion` or `embedding`
* `vendor_name`: `OpenAI`
* `function_name`: name of the instrumented SDK method (e.g. `create`, `createStreaming`)

A supportability metric is recorded for every invocation:

`Supportability/{language}/ML/{vendor_name}/{vendor_version}`

* `language`: `Java`
* `vendor_name`: `OpenAI`
* `vendor_version`: instrumentation module version

## Config

### YAML

* `ai_monitoring.enabled` — controls all AI Monitoring functionality. Set to `true` to enable.
* `ai_monitoring.record_content.enabled` — controls whether `content` / `input` attributes are added to LLM events.
  Set to `false` to suppress prompt and response text from LLM events while keeping the rest of the telemetry.
* `ai_monitoring.streaming.enabled` — controls whether streaming chat completion calls produce LLM events.

### Environment Variables

```
NEW_RELIC_AI_MONITORING_ENABLED
NEW_RELIC_AI_MONITORING_RECORD_CONTENT_ENABLED
NEW_RELIC_AI_MONITORING_STREAMING_ENABLED
```

### System Properties

```
-Dnewrelic.config.ai_monitoring.enabled
-Dnewrelic.config.ai_monitoring.record_content.enabled
-Dnewrelic.config.ai_monitoring.streaming.enabled
```
