import 'package:flutter_test/flutter_test.dart';
import 'package:glucomate/core/router/app_router.dart';

void main() {
  test('인사이트 상세 경로는 숫자 ID만 받는다 (잘못된 링크는 목록으로)', () {
    expect(Routes.insightDetail(3), '/insights/3');
    expect(insightIdOf('3'), 3);
    expect(insightIdOf('abc'), isNull);
    expect(insightIdOf(null), isNull);
  });
}
