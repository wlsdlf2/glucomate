package com.glucomate.auth.apple;

/** Apple 서버 알림의 종류와 Apple 사용자 ID */
public record AppleNotification(String type, String subject) {

}
