import 'package:flutter_test/flutter_test.dart';
import 'package:glucomate/features/records/timeline.dart';
import 'package:glucomate/features/records/timeline_rows.dart';

import 'package:glucomate/features/outbox/outbox.dart';

import 'timeline_fixture.dart';

/// 서울 시각으로 보여 준다 (UTC + 9)
DateTime seoul(DateTime utc) => utc.toUtc().add(const Duration(hours: 9));

List<TimelineRow> rowsOf(Map<String, Object?> json) => timelineRows(TimelineDay.fromJson(json), toLocal: seoul);

void main() {
  group('타임라인 행', () {
    test('공복 값은 시각 · "공복 혈당" · 수치로 보인다', () {
      final rows = rowsOf(dayJson(fasting: fastingJson()));

      expect(rows.single.time, '07:42');
      expect(rows.single.title, '공복 혈당');
      expect(rows.single.value, '112');
    });

    test('식사는 "끼니 식사"와 메뉴 · 탄수 정도로 보인다', () {
      final row = rowsOf(dayJson(items: [mealJson()])).single;

      expect(row.time, '08:05');
      expect(row.title, '아침 식사');
      expect(row.subtitle, '토스트, 계란 · 보통');
    });

    test('메뉴 없이 알림에서 기록한 식사는 "알림에서 기록 · 메뉴 추가하기"', () {
      final row = rowsOf(
        dayJson(
          items: [mealJson(mealType: 'LUNCH', menuText: null, carbsLevel: null, source: 'NOTIFICATION')],
        ),
      ).single;

      expect(row.title, '점심 식사');
      expect(row.subtitle, '알림에서 기록 · 메뉴 추가하기');
    });

    test('탄수를 그램으로 적었으면 "탄수 60g", 간식은 "간식"', () {
      final row = rowsOf(
        dayJson(
          items: [mealJson(mealType: 'SNACK', menuText: '사과', carbsLevel: null, carbsG: 60)],
        ),
      ).single;

      expect(row.title, '간식');
      expect(row.subtitle, '사과 · 탄수 60g');
    });

    test('짝의 식후 혈당은 그 시각에 "끼니 식후 혈당" 행으로 보이고, 식사부터 걸린 시간을 적는다', () {
      final rows = rowsOf(
        dayJson(
          items: [
            mealJson(pair: pairJson(after: pointJson(31, 138, '2026-12-16T01:10:00Z'))),
            exerciseJson(startedAt: '2026-12-16T00:30:00Z'),
          ],
        ),
      );

      expect(rows.map((row) => row.time), ['08:05', '09:30', '10:10']);
      expect(rows[2].title, '아침 식후 혈당');
      expect(rows[2].subtitle, '식사 2시간 5분 뒤');
      expect(rows[2].value, '138');
    });

    test('식사 딱 2시간 뒤면 "식사 2시간 뒤", 1시간이 안 되면 "식사 50분 뒤"', () {
      final rows = rowsOf(
        dayJson(
          items: [
            mealJson(id: 1, pair: pairJson(after: pointJson(31, 138, '2026-12-16T01:05:00Z'))),
            mealJson(
              id: 2,
              mealType: 'LUNCH',
              eatenAt: '2026-12-16T03:00:00Z',
              pair: pairJson(after: pointJson(32, 140, '2026-12-16T03:50:00Z')),
            ),
          ],
        ),
      );

      expect(rows.where((row) => row.title.endsWith('식후 혈당')).map((row) => row.subtitle), ['식사 2시간 뒤', '식사 50분 뒤']);
    });

    test('짝의 식전 혈당은 "끼니 식전 혈당" 행으로, 공복 값과 같은 기록이면 한 번만 보인다', () {
      final withBefore = rowsOf(
        dayJson(
          items: [
            mealJson(
              mealType: 'LUNCH',
              eatenAt: '2026-12-16T03:00:00Z',
              pair: pairJson(before: pointJson(40, 101, '2026-12-16T02:50:00Z')),
            ),
          ],
        ),
      );
      expect(withBefore.map((row) => row.title), ['점심 식전 혈당', '점심 식사']);

      final fastingBefore = rowsOf(
        dayJson(
          fasting: fastingJson(id: 1),
          items: [mealJson(pair: pairJson(before: pointJson(1, 112, '2026-12-15T22:42:00Z')))],
        ),
      );
      expect(fastingBefore.map((row) => row.title), ['공복 혈당', '아침 식사']);
    });

    test('자정 넘어 잰 식후 혈당은 식사한 날에 보이지 않는다 (다음 날 혈당 행으로 나옴)', () {
      final rows = rowsOf(
        dayJson(
          items: [
            mealJson(
              mealType: 'DINNER',
              eatenAt: '2026-12-16T14:00:00Z',
              pair: pairJson(after: pointJson(31, 150, '2026-12-16T16:00:00Z')),
            ),
          ],
        ),
      );

      expect(rows.map((row) => row.title), ['저녁 식사']);
    });

    test('식후 혈당이 아직 없고 알림이 예약돼 있으면 알림 시각에 "대기" 행이 보인다', () {
      final rows = rowsOf(
        dayJson(
          items: [
            mealJson(mealType: 'DINNER', eatenAt: '2026-12-16T09:05:00Z', postMealAlarmAt: '2026-12-16T11:05:00Z'),
          ],
        ),
      );

      expect(rows[1].time, '20:05');
      expect(rows[1].title, '저녁 식후 혈당');
      expect(rows[1].subtitle, '알림 예정');
      expect(rows[1].status, '대기');
      expect(rows[1].kind, TimelineRowKind.waiting);
    });

    test('식후 알림이 다음 날 새벽이면 대기 행에 "내일"을 붙인다 (PR #39 리뷰)', () {
      final rows = rowsOf(
        dayJson(
          items: [
            mealJson(mealType: 'SNACK', eatenAt: '2026-12-16T13:30:00Z', postMealAlarmAt: '2026-12-16T15:30:00Z'),
          ],
        ),
      );

      expect(rows[1].time, '00:30');
      expect(rows[1].subtitle, '알림 예정 · 내일');
    });

    test('식후 혈당을 이미 적었으면 알림 시각이 있어도 대기 행이 없다', () {
      final rows = rowsOf(
        dayJson(
          items: [
            mealJson(
              pair: pairJson(after: pointJson(31, 138, '2026-12-16T01:05:00Z')),
              postMealAlarmAt: '2026-12-16T02:00:00Z',
            ),
          ],
        ),
      );

      expect(rows.where((row) => row.kind == TimelineRowKind.waiting), isEmpty);
    });

    test('운동은 "종류 n분"과 식후 운동 · 강도로 보인다', () {
      final rows = rowsOf(
        dayJson(
          items: [
            exerciseJson(),
            exerciseJson(
              id: 21,
              kind: 'STRENGTH',
              startedAt: '2026-12-16T12:00:00Z',
              durationMin: 40,
              intensity: 'HARD',
              afterMeal: false,
            ),
          ],
        ),
      );

      expect(rows[0].time, '19:40');
      expect(rows[0].title, '걷기 15분');
      expect(rows[0].subtitle, '식후 운동 · 가벼움');
      expect(rows[1].title, '근력 운동 40분');
      expect(rows[1].subtitle, '힘듦');
    });

    test('짝에 쓰이지 않은 혈당은 측정 상황 이름과 수치로 보인다', () {
      final rows = rowsOf(
        dayJson(
          items: [
            glucoseJson(context: 'BEDTIME', at: '2026-12-16T13:30:00Z'),
            glucoseJson(id: 31, context: 'OTHER', at: '2026-12-16T14:00:00Z', value: 99),
          ],
        ),
      );

      expect(rows.map((row) => row.title), ['자기 전 혈당', '혈당']);
      expect(rows[1].value, '99');
    });

    test('전날 식사의 식후 값으로 쓰인 혈당은 "식후 혈당 · 어젯밤 식사 뒤"', () {
      final row = rowsOf(
        dayJson(
          items: [glucoseJson(context: 'AFTER_MEAL', at: '2026-12-15T16:00:00Z', pairedMealId: 9)],
        ),
      ).single;

      expect(row.time, '01:00');
      expect(row.title, '식후 혈당');
      expect(row.subtitle, '어젯밤 식사 뒤');
    });

    test('행은 시각순이고, 같은 시각이면 혈당 → 식사 → 운동 순서', () {
      final rows = rowsOf(
        dayJson(
          fasting: fastingJson(at: '2026-12-15T23:00:00Z'),
          items: [
            mealJson(eatenAt: '2026-12-15T23:00:00Z'),
            exerciseJson(startedAt: '2026-12-15T23:00:00Z'),
            glucoseJson(at: '2026-12-15T22:00:00Z'),
          ],
        ),
      );

      expect(rows.map((row) => row.title), ['혈당', '공복 혈당', '아침 식사', '걷기 15분']);
    });

    test('기록이 없는 날은 행이 없다', () {
      expect(rowsOf(dayJson()), isEmpty);
    });
  });

  group('식후 알림 안내 줄', () {
    test('대기 행이 있으면 가장 이른 알림 시각을 알려 준다', () {
      final rows = rowsOf(
        dayJson(
          items: [
            mealJson(eatenAt: '2026-12-16T03:00:00Z', mealType: 'LUNCH', postMealAlarmAt: '2026-12-16T05:00:00Z'),
            mealJson(
              id: 11,
              eatenAt: '2026-12-16T09:05:00Z',
              mealType: 'DINNER',
              postMealAlarmAt: '2026-12-16T11:05:00Z',
            ),
          ],
        ),
      );

      expect(alarmNote(rows), '식후 혈당은 14:00에 알려드려요');
    });

    test('가장 이른 알림이 다음 날이면 "내일"을 붙인다 (PR #39 리뷰)', () {
      final rows = rowsOf(
        dayJson(
          items: [
            mealJson(mealType: 'SNACK', eatenAt: '2026-12-16T13:30:00Z', postMealAlarmAt: '2026-12-16T15:30:00Z'),
          ],
        ),
      );

      expect(alarmNote(rows), '식후 혈당은 내일 00:30에 알려드려요');
    });

    test('대기 행이 없으면 안내 줄도 없다', () {
      expect(alarmNote(rowsOf(dayJson(items: [mealJson()]))), isNull);
    });
  });

  group('행을 누르면 고칠 기록 (E단계)', () {
    test('혈당 행은 혈당 기록 id와 측정 시각, 식사 · 운동 행은 그 항목, 대기 행은 없음', () {
      final meal = mealJson(pair: pairJson(after: pointJson(31, 138, '2026-12-16T01:10:00Z')), postMealAlarmAt: null);
      final dinner = mealJson(
        id: 11,
        mealType: 'DINNER',
        eatenAt: '2026-12-16T09:05:00Z',
        postMealAlarmAt: '2026-12-16T11:05:00Z',
      );
      final rows = rowsOf(
        dayJson(
          fasting: fastingJson(id: 1),
          items: [
            meal,
            dinner,
            exerciseJson(id: 20, startedAt: '2026-12-16T10:40:00Z'),
            glucoseJson(id: 30, at: '2026-12-16T12:00:00Z'),
          ],
        ),
      );
      RecordRef? refOf(String title) => rows.firstWhere((row) => row.title == title).ref;

      expect(refOf('공복 혈당'), GlucoseRef(id: 1, measuredAt: DateTime.utc(2026, 12, 15, 22, 42)));
      expect(refOf('아침 식후 혈당'), GlucoseRef(id: 31, measuredAt: DateTime.utc(2026, 12, 16, 1, 10)));
      expect((refOf('아침 식사')! as MealRef).meal.id, 10);
      expect((refOf('걷기 15분')! as ExerciseRef).exercise.id, 20);
      expect(refOf('혈당'), GlucoseRef(id: 30, measuredAt: DateTime.utc(2026, 12, 16, 12)));
      expect(rows.singleWhere((row) => row.kind == TimelineRowKind.waiting).ref, isNull);
    });
  });

  group('아직 못 보낸 기록', () {
    OutboxItem queued(int id, OutboxKind kind, Map<String, dynamic> body, {OutboxState state = OutboxState.pending}) =>
        OutboxItem(
          id: id,
          userId: 7,
          kind: kind,
          clientRequestId: 'k$id',
          body: body,
          createdAt: DateTime.utc(2026, 12, 16),
          attempts: 0,
          nextAttemptAt: DateTime.utc(2026, 12, 16),
          state: state,
        );

    test('그날 것만 시각순으로, 오른쪽에 "보내는 중" · "보내지 못함". 누를 수 없다', () {
      final rows = queuedRows(
        [
          queued(1, OutboxKind.glucose, {'valueMgDl': 118, 'measuredAt': '2026-12-15T22:40:00Z', 'context': 'FASTING'}),
          queued(2, OutboxKind.meal, {'mealType': 'BREAKFAST', 'eatenAt': '2026-12-15T23:10:00Z', 'menuText': '토스트'}),
          queued(3, OutboxKind.exercise, {
            'kind': 'WALK',
            'startedAt': '2026-12-16T09:00:00Z',
            'durationMin': 20,
            'intensity': 'LIGHT',
          }, state: OutboxState.failed),
          queued(4, OutboxKind.glucose, {'valueMgDl': 99, 'measuredAt': '2026-12-16T15:30:00Z', 'context': 'OTHER'}),
        ],
        DateTime(2026, 12, 16),
        toLocal: seoul,
      );

      expect(rows.map((r) => '${r.time} ${r.title} ${r.value ?? r.subtitle ?? ''} ${r.status}'), [
        '07:40 공복 혈당 118 보내는 중',
        '08:10 아침 식사 토스트 보내는 중',
        '18:00 걷기 20분 가벼움 보내지 못함',
      ]);
      expect(rows.every((r) => r.ref == null), isTrue);
    });
  });
}
