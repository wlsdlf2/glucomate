package com.glucomate.record;

/**
 * 기록을 삭제했다 (soft delete). 수치 · 메뉴 · 메모는 담지 않는다.
 *
 * @param recordType GLUCOSE · MEAL · EXERCISE
 */
public record RecordDeleted(String recordType, long recordId, long userId) {

}
