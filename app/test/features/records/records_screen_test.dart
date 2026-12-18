import 'package:flutter_test/flutter_test.dart';
import 'package:glucomate/core/api/api_exception.dart';
import 'package:glucomate/features/records/records_screen.dart';
import 'package:glucomate/features/records/timeline.dart';
import 'package:material_ui/material_ui.dart';
import 'package:mocktail/mocktail.dart';

import '../../support/screen_harness.dart';
import 'timeline_fixture.dart';

TimelineDay day(
  String date, {
  List<Object?> items = const [],
  Map<String, Object?>? fasting,
}) => TimelineDay.fromJson(dayJson(date: date, items: items, fasting: fasting));

void main() {
  late MockTimelineApi api;

  setUpAll(() => registerFallbackValue(DateTime(2000)));

  setUp(() {
    api = MockTimelineApi();
    when(() => api.day(any())).thenAnswer((invocation) async {
      final date = invocation.positionalArguments.single as DateTime;
      return day(
        '${date.year}-${date.month.toString().padLeft(2, '0')}-${date.day.toString().padLeft(2, '0')}',
      );
    });
  });

  testWidgets('처음에는 오늘 기록을 시각순 행으로 보여 준다', (tester) async {
    when(() => api.day(DateTime(2026, 12, 16))).thenAnswer(
      (_) async => day(
        '2026-12-16',
        fasting: fastingJson(),
        items: [
          mealJson(),
          exerciseJson(startedAt: '2026-12-16T00:30:00Z'),
        ],
      ),
    );

    await pumpScreen(tester, const RecordsScreen(), timelineApi: api);

    expect(find.text('12월 16일 기록'), findsOneWidget);
    expect(find.text('공복 혈당'), findsOneWidget);
    expect(find.text('112'), findsOneWidget);
    expect(find.text('아침 식사'), findsOneWidget);
    expect(find.text('토스트, 계란 · 보통'), findsOneWidget);
    expect(find.text('걷기 15분'), findsOneWidget);
    expect(
      tester.getTopLeft(find.text('공복 혈당')).dy,
      lessThan(tester.getTopLeft(find.text('아침 식사')).dy),
    );
  });

  testWidgets('오늘에서는 다음 날로 갈 수 없고, 전날로 가면 그날 기록을 불러온다', (tester) async {
    await pumpScreen(tester, const RecordsScreen(), timelineApi: api);
    final next = find.byKey(const Key('records-next-day'));

    await tester.tap(next);
    await tester.pumpAndSettle();
    expect(find.text('12월 16일 기록'), findsOneWidget);

    await tester.tap(find.byKey(const Key('records-prev-day')));
    await tester.pumpAndSettle();
    expect(find.text('12월 15일 기록'), findsOneWidget);
    verify(() => api.day(DateTime(2026, 12, 15))).called(1);

    await tester.tap(next);
    await tester.pumpAndSettle();
    expect(find.text('12월 16일 기록'), findsOneWidget);
  });

  testWidgets('기록이 없는 날은 안내 문구를 보여 준다', (tester) async {
    await pumpScreen(tester, const RecordsScreen(), timelineApi: api);

    expect(find.text('아직 기록이 없어요'), findsOneWidget);
  });

  testWidgets('식후 알림이 예약돼 있으면 대기 행과 안내 줄을 보여 준다', (tester) async {
    when(() => api.day(DateTime(2026, 12, 16))).thenAnswer(
      (_) async => day(
        '2026-12-16',
        items: [
          mealJson(
            mealType: 'DINNER',
            eatenAt: '2026-12-16T05:30:00Z',
            postMealAlarmAt: '2026-12-16T07:30:00Z',
          ),
        ],
      ),
    );

    await pumpScreen(tester, const RecordsScreen(), timelineApi: api);

    expect(find.text('대기'), findsOneWidget);
    expect(find.text('식후 혈당은 16:30에 알려드려요'), findsOneWidget);
  });

  testWidgets('불러오지 못하면 오류와 다시 시도 버튼, 다시 시도하면 기록을 보여 준다', (tester) async {
    var calls = 0;
    when(() => api.day(DateTime(2026, 12, 16))).thenAnswer((_) async {
      calls++;
      if (calls == 1) throw const NetworkException();
      return day('2026-12-16', items: [mealJson()]);
    });

    await pumpScreen(tester, const RecordsScreen(), timelineApi: api);
    expect(find.text('인터넷 연결을 확인해 주세요.'), findsOneWidget);

    await tester.tap(find.text('다시 시도'));
    await tester.pumpAndSettle();
    expect(find.text('아침 식사'), findsOneWidget);
  });

  testWidgets('아래에 혈당 · 식사 · 운동 적기 버튼이 있고, 별사탕 · 실험 표시는 없다', (tester) async {
    await pumpScreen(tester, const RecordsScreen(), timelineApi: api);

    expect(find.text('+ 혈당'), findsOneWidget);
    expect(find.text('+ 식사'), findsOneWidget);
    expect(find.text('+ 운동'), findsOneWidget);
    expect(find.textContaining('별사탕'), findsNothing);
    expect(find.textContaining('실험'), findsNothing);
  });
}
