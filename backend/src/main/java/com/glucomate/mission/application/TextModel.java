package com.glucomate.mission.application;

/** 문장을 다듬는 외부 AI. 혈당 수치 · 메모 · 메뉴 이름 · 사용자 식별자는 보내지 않는다 (CLAUDE.md) */
@FunctionalInterface
public interface TextModel {

	String complete(String system, String user) throws Exception;

}
