package com.glucomate.record;

import java.time.Instant;

/**
 * 운동 기록을 새로 저장했다. 같은 clientRequestId로 다시 보낸 요청에서는 발행하지 않는다.
 *
 * <p>
 * 시작 시각 · 운동 시간은 식후 운동 판정(I-03 · M-02)에 쓴다. 종류 · 강도는 담지 않는다.
 */
public record ExerciseRecorded(long recordId, long userId, Instant startedAt, int durationMin) {

}
