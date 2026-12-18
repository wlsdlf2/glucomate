import 'package:flutter_test/flutter_test.dart';
import 'package:glucomate/features/records/records_screen.dart';

void main() {
  test('기록 탭 제목은 "월 일 기록"', () {
    expect(recordsTitle(DateTime(2026, 12, 16)), '12월 16일 기록');
    expect(recordsTitle(DateTime(2027, 1, 1)), '1월 1일 기록');
  });
}
