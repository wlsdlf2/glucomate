package com.glucomate.mission.application;

import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.glucomate.mission.domain.MissionCopy;
import com.glucomate.mission.domain.MissionTarget;
import com.glucomate.mission.domain.PolishedTitleRule;
import com.glucomate.mission.domain.TitleFrame;

/**
 * 실험 제목: 템플릿 문구를 AI로 다듬는다 (docs/phase4-issues.md 36번). 대상 이름은 {대상}으로 비운 틀만 보내고, 꺼짐 · 모델
 * 없음 · 실패 · 시간 초과 · 조건에 맞지 않음이면 템플릿 문구.
 */
public class MissionTitles implements AutoCloseable {

	private static final Logger log = LoggerFactory.getLogger(MissionTitles.class);

	static final String SYSTEM = """
			너는 혈당 기록 앱의 문구 편집자야. 사용자가 한 주 동안 해 볼 작은 실험의 제목을 받는다.
			뜻은 그대로 두고 친근한 질문형 한 문장으로만 다듬어. 설명 · 따옴표 · 줄바꿈 없이 문장만 답해.
			숫자는 바꾸거나 더하지 마.
			의학적 판단 · 약 · 결과 약속을 넣지 마. 쓰지 않는 말: 예측, 치료, 개선 효과, 위험해요, 비정상, 용량, 복용.""";

	/** 대상 자리가 있는 틀에만 덧붙인다 (없는 틀에 끼워 넣어 실패하지 않게) */
	static final String PLACEHOLDER = "\n{대상}은 글자 그대로 한 번 남겨.";

	private final MissionCopy copy;

	private final PolishedTitleRule rule;

	private final Optional<TextModel> model;

	private final boolean enabled;

	private final Duration timeout;

	private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();

	public MissionTitles(MissionCopy copy, PolishedTitleRule rule, Optional<TextModel> model, boolean enabled,
			Duration timeout) {
		this.copy = copy;
		this.rule = rule;
		this.model = model;
		this.enabled = enabled;
		this.timeout = timeout;
	}

	/** AI 다듬기를 쓰는지 (켜짐 · 모델 있음) */
	public boolean active() {
		return enabled && model.isPresent();
	}

	public String template(MissionTarget target) {
		return copy.title(target);
	}

	/** 빈을 닫을 때 다듬기 스레드를 정리한다 */
	@Override
	public void close() {
		executor.shutdownNow();
	}

	public String title(MissionTarget target) {
		var template = copy.title(target);
		if (!enabled || model.isEmpty()) {
			return template;
		}
		var frame = copy.titleFrame(target);
		var system = frame.text().contains(TitleFrame.PLACEHOLDER) ? SYSTEM + PLACEHOLDER : SYSTEM;
		var future = executor.submit(() -> model.get().complete(system, frame.text()));
		try {
			var polished = rule.clean(future.get(timeout.toMillis(), TimeUnit.MILLISECONDS));
			return rule.accept(frame.text(), polished) ? frame.fill(polished) : template;
		}
		catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			return template;
		}
		catch (Exception e) {
			future.cancel(true);
			// 예외 메시지에는 보낸 문장이 들어갈 수 있어 종류만 남긴다
			log.info("실험 제목 다듬기 실패, 템플릿 사용 template={} error={}", target.template().code(),
					e.getClass().getSimpleName());
			return template;
		}
	}

}
