package com.glucomate.user.profile;

/**
 * 목표 혈당 범위 (mg/dL). 식후 목표는 최소를 비워 둘 수 있다 (null).
 */
public record TargetRange(Integer min, Integer max) {

}
