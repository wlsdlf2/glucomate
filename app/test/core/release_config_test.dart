import 'dart:io';

import 'package:flutter_test/flutter_test.dart';

/// 릴리스 설정이 되돌아가지 않게 (docs/security-check.md)
void main() {
  test('Android: 기록과 토큰을 백업 · 기기 이전으로 내보내지 않고, 암호화하지 않은 통신을 켜지 않는다', () {
    final manifest = File('android/app/src/main/AndroidManifest.xml').readAsStringSync();

    expect(manifest, contains('android:allowBackup="false"'));
    expect(manifest, contains('android:dataExtractionRules="@xml/data_extraction_rules"'));
    expect(manifest, isNot(contains('usesCleartextTraffic="true"')));
  });

  test('Android: 릴리스를 디버그 키로 서명하지 않는다', () {
    final gradle = File('android/app/build.gradle.kts').readAsStringSync();

    expect(gradle, isNot(contains('getByName("debug")')));
  });

  test('iOS: https가 아닌 통신을 허용하지 않는다', () {
    expect(File('ios/Runner/Info.plist').readAsStringSync(), isNot(contains('NSAllowsArbitraryLoads')));
  });

  test('iOS: 아이폰 전용이다', () {
    final project = File('ios/Runner.xcodeproj/project.pbxproj').readAsStringSync();

    expect(project, contains('TARGETED_DEVICE_FAMILY = "1";'));
    expect(project, isNot(contains('TARGETED_DEVICE_FAMILY = "1,2";')));
  });

  test('iOS: 개인정보 매니페스트가 앱에 담기고, 추적하지 않으며, 수집 항목이 신고 답안과 같다', () {
    final manifest = File('ios/Runner/PrivacyInfo.xcprivacy').readAsStringSync();
    final project = File('ios/Runner.xcodeproj/project.pbxproj').readAsStringSync();

    expect(project, contains('PrivacyInfo.xcprivacy in Resources'));
    expect(manifest, matches(RegExp(r'<key>NSPrivacyTracking</key>\s*<false/>')));
    expect(
      RegExp(r'<key>NSPrivacyCollectedDataType</key>\s*<string>NSPrivacyCollectedDataType(\w+)</string>')
          .allMatches(manifest)
          .map((m) => m[1])
          .toSet(),
      {'UserID', 'Health', 'Fitness', 'OtherUserContent', 'DeviceID', 'ProductInteraction'},
    );
  });
}
