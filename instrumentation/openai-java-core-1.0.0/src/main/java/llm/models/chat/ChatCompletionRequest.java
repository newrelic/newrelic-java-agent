/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package llm.models.chat;

import com.openai.models.chat.completions.ChatCompletionAssistantMessageParam;
import com.openai.models.chat.completions.ChatCompletionCreateParams;
import com.openai.models.chat.completions.ChatCompletionDeveloperMessageParam;
import com.openai.models.chat.completions.ChatCompletionMessageParam;
import com.openai.models.chat.completions.ChatCompletionSystemMessageParam;
import com.openai.models.chat.completions.ChatCompletionToolMessageParam;
import com.openai.models.chat.completions.ChatCompletionUserMessageParam;
import llm.models.ModelRequest;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static llm.models.ModelRequest.logParsingFailure;

public class ChatCompletionRequest implements ModelRequest {

    private final String modelId;
    private final int maxTokens;
    private final float temperature;
    private final List<String> messages;
    private final List<String> roles;

    public ChatCompletionRequest(ChatCompletionCreateParams params) {
        if (params == null) {
            logParsingFailure(null, "ChatCompletionCreateParams is null");
            this.modelId = "";
            this.maxTokens = 0;
            this.temperature = 0f;
            this.messages = Collections.emptyList();
            this.roles = Collections.emptyList();
            return;
        }

        this.modelId = extractModelId(params);
        this.maxTokens = extractMaxTokens(params);
        this.temperature = extractTemperature(params);
        this.messages = extractMessages(params);
        this.roles = extractRoles(params);
    }

    @Override
    public String getModelId() {
        return modelId;
    }

    @Override
    public String getRequestRole(int index) {
        if (index < 0 || index >= roles.size()) {
            return "";
        }
        return roles.get(index);
    }

    @Override
    public int getMaxTokensToSample() {
        return maxTokens;
    }

    @Override
    public float getTemperature() {
        return temperature;
    }

    @Override
    public String getRequestMessage(int index) {
        if (index < 0 || index >= messages.size()) {
            return "";
        }
        return messages.get(index);
    }

    @Override
    public int getNumberOfRequestMessages() {
        return messages.size();
    }

    @Override
    public String getInputText(int index) {
        return "";
    }

    @Override
    public int getNumberOfInputTextMessages() {
        return 0;
    }

    private static String extractModelId(ChatCompletionCreateParams params) {
        try {
            String extractedModelId = params.model().asString();
            if (extractedModelId.isEmpty()) {
                logParsingFailure(null, "modelId is empty");
            }
            return extractedModelId;
        } catch (Exception e) {
            logParsingFailure(e, "modelId");
            return "";
        }
    }

    private static int extractMaxTokens(ChatCompletionCreateParams params) {
        try {
            Optional<Long> maxCompletionTokens = params.maxCompletionTokens();
            return maxCompletionTokens.isPresent() ? maxCompletionTokens.get().intValue() : 0;
        } catch (Exception e) {
            logParsingFailure(e, "maxCompletionTokens");
            return 0;
        }
    }

    private static float extractTemperature(ChatCompletionCreateParams params) {
        try {
            Optional<Double> extractedTemp = params.temperature();
            return extractedTemp.isPresent() ? extractedTemp.get().floatValue() : 0f;
        } catch (Exception e) {
            logParsingFailure(e, "temperature");
            return 0f;
        }
    }

    private static List<String> extractMessages(ChatCompletionCreateParams params) {
        try {
            List<ChatCompletionMessageParam> messagesParam = params.messages();
            if (messagesParam.isEmpty()) {
                logParsingFailure(null, "messages is empty");
            }
            List<String> extractedMessages = new ArrayList<>();
            for (ChatCompletionMessageParam message : messagesParam) {
                extractedMessages.add(extractContent(message));
            }
            return extractedMessages;
        } catch (Exception e) {
            logParsingFailure(e, "messages");
            return Collections.emptyList();
        }
    }

    private static String extractContent(ChatCompletionMessageParam messageParam) {
        if (messageParam == null) {
            return "";
        }
        try {
            if (messageParam.isSystem()) {
                return stringFromSystemContent(messageParam.asSystem().content());
            } else if (messageParam.isUser()) {
                return stringFromUserContent(messageParam.asUser().content());
            } else if (messageParam.isTool()) {
                return stringFromToolContent(messageParam.asTool().content());
            } else if (messageParam.isDeveloper()) {
                return stringFromDeveloperContent(messageParam.asDeveloper().content());
            } else if (messageParam.isAssistant()) {
                ChatCompletionAssistantMessageParam.Content content = messageParam.asAssistant().content().orElse(null);
                return stringFromAssistantContent(content);
            }
        } catch (Exception e) {
            logParsingFailure(e, "message content");
        }
        return "";
    }

    private static List<String> extractRoles(ChatCompletionCreateParams params) {
        try {
            List<ChatCompletionMessageParam> messagesParam = params.messages();
            List<String> extractedRoles = new ArrayList<>();
            for (ChatCompletionMessageParam message : messagesParam) {
                extractedRoles.add(extractRole(message));
            }
            return extractedRoles;
        } catch (Exception e) {
            logParsingFailure(e, "roles");
            return Collections.emptyList();
        }
    }

    private static String extractRole(ChatCompletionMessageParam message) {
        if (message == null) return "";
        if (message.isSystem()) return "system";
        if (message.isUser()) return "user";
        if (message.isAssistant()) return "assistant";
        if (message.isTool()) return "tool";
        if (message.isDeveloper()) return "developer";
        return "";
    }

    private static String stringFromSystemContent(ChatCompletionSystemMessageParam.Content content) {
        if (content == null) {
            return "";
        }
        try {
            if (content.isText()) {
                return content.asText();
            }
        } catch (Exception e) {
            logParsingFailure(e, "system message content");
        }
        return "";
    }

    private static String stringFromUserContent(ChatCompletionUserMessageParam.Content content) {
        if (content == null) {
            return "";
        }
        try {
            if (content.isText()) {
                return content.asText();
            }
        } catch (Exception e) {
            logParsingFailure(e, "user message content");
        }
        return "";
    }

    private static String stringFromAssistantContent(ChatCompletionAssistantMessageParam.Content content) {
        if (content == null) {
            return "";
        }

        try {
            if (content.isText()) {
                return content.asText();
            }
        } catch (Exception e) {
            logParsingFailure(e, "assistant message content");
        }
        return "";
    }

    private static String stringFromToolContent(ChatCompletionToolMessageParam.Content content) {
        if (content == null) {
            return "";
        }
        try {
            if (content.isText()) {
                return content.asText();
            }
        } catch (Exception e) {
            logParsingFailure(e, "tool message content");
        }
        return "";
    }

    private static String stringFromDeveloperContent(ChatCompletionDeveloperMessageParam.Content content) {
        if (content == null) {
            return "";
        }

        try {
            if (content.isText()) {
                return content.asText();
            }
        } catch (Exception e) {
            logParsingFailure(e, "developer message content");
        }
        return "";
    }
}