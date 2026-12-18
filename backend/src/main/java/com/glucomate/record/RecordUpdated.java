package com.glucomate.record;

/**
 * 기록을 수정했다. 바뀐 것이 없는 수정은 발행하지 않는다. 수치 · 메뉴 · 메모는 담지 않는다.
 *
 * @param recordType GLUCOSE · MEAL · EXERCISE
 */
public record RecordUpdated(String recordType, long recordId, long userId) {

}
