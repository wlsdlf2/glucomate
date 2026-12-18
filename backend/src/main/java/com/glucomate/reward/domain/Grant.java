package com.glucomate.reward.domain;

/** 그날 이미 준 별사탕 한 건 (원장 행) */
public record Grant(RewardReason reason, String detail, int amount) {
}
