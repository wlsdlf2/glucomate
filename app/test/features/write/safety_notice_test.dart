import 'dart:io';

import 'package:flutter_test/flutter_test.dart';
import 'package:glucomate/features/write/records_api.dart';

/// 서버 설정 파일의 glucomate.safety.* 값 (yaml 패키지 없이 이 두 줄만 읽는다)
int _serverSetting(String key) {
  final yml = File('../backend/src/main/resources/application.yml').readAsStringSync();
  final match = RegExp('^\\s+$key:\\s*(\\d+)', multiLine: true).firstMatch(yml);
  if (match == null) fail('서버 application.yml에 $key가 없음');
  return int.parse(match.group(1)!);
}

void main() {
  test('기기의 낮은 · 높은 수치 기준은 서버 설정(glucomate.safety.*)과 같다 (오프라인 안내와 온라인 안내가 어긋나지 않게)', () {
    expect(SafetyNotice.lowThreshold, _serverSetting('low-threshold'));
    expect(SafetyNotice.highThreshold, _serverSetting('high-threshold'));
    expect(SafetyNotice.veryLowThreshold, _serverSetting('very-low-threshold'));
  });
}
