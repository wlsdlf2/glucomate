package com.glucomate.user.profile;

/**
 * 프로필 값의 허용 범위.
 *
 * @param glucoseMin 목표 범위 최솟값 (혈당 입력 범위와 같음, glucose.min-mg-dl)
 * @param glucoseMax 목표 범위 최댓값 (glucose.max-mg-dl)
 * @param alarmMinMinutes 식후 알림 시간 최솟값 (페어링 식후 창 시작, pairing.after-min-minutes)
 * @param alarmMaxMinutes 식후 알림 시간 최댓값 (페어링 식후 창 끝, pairing.after-max-minutes)
 */
public record ProfileLimits(int glucoseMin, int glucoseMax, int alarmMinMinutes, int alarmMaxMinutes) {

}
