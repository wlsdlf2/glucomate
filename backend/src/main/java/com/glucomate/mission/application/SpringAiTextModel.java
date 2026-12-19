package com.glucomate.mission.application;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;

/** Spring AI 모델로 문장을 다듬는다 (공급자는 spring.ai.model.chat 설정) */
public class SpringAiTextModel implements TextModel {

	private final ChatClient client;

	public SpringAiTextModel(ChatModel model) {
		this.client = ChatClient.create(model);
	}

	@Override
	public String complete(String system, String user) {
		return client.prompt().system(system).user(user).call().content();
	}

}
