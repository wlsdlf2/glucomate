package com.glucomate.record.domain.query;

/**
 * 기록 목록 한 페이지의 크기.
 *
 * @param defaultSize size를 보내지 않았을 때 (record.page-default-size)
 * @param maxSize 최대 (record.page-max-size)
 */
public record PageLimits(int defaultSize, int maxSize) {

}
