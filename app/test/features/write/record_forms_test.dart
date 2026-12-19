import 'package:flutter_test/flutter_test.dart';
import 'package:glucomate/features/records/timeline.dart';
import 'package:glucomate/features/write/record_forms.dart';

final _at = DateTime.utc(2026, 12, 16, 6, 30);
final _now = DateTime.utc(2026, 12, 16, 6, 31);

void main() {
  group('혈당 입력', () {
    GlucoseForm form({String value = '112', String memo = ''}) => GlucoseForm(
      clientRequestId: 'req-1',
      context: GlucoseContext.fasting,
      valueText: value,
      measuredAt: _at,
      memo: memo,
    );

    test('수치를 숫자로 적어야 저장할 수 있다 (범위는 서버가 확인)', () {
      expect(form(value: '').canSave, isFalse);
      expect(form(value: '1a2').canSave, isFalse);
      expect(form(value: '112').canSave, isTrue);
      expect(form(value: '5').canSave, isTrue);
    });

    test('저장 요청: 멱등 키 · 수치 · UTC 시각 · 측정 구분 · 입력 시각', () {
      expect(form().toRequest(recordedAt: _now), {
        'clientRequestId': 'req-1',
        'valueMgDl': 112,
        'measuredAt': '2026-12-16T06:30:00.000Z',
        'context': 'FASTING',
        'memo': null,
        'recordedAt': '2026-12-16T06:31:00.000Z',
      });
    });

    test('메모는 앞뒤 공백을 지우고, 비었으면 보내지 않는다', () {
      expect(form(memo: '  운동 후  ').toRequest(recordedAt: _now)['memo'], '운동 후');
      expect(form(memo: '   ').toRequest(recordedAt: _now)['memo'], isNull);
    });
  });

  group('식사 입력', () {
    test('저장 요청: 메뉴는 공백을 지우고 비었으면 null, 탄수 정도는 고르지 않으면 null, 출처는 앱', () {
      final form = MealForm(clientRequestId: 'req-2', mealType: MealType.dinner, menu: ' 김치찌개 ', eatenAt: _at);

      expect(form.toRequest(recordedAt: _now), {
        'clientRequestId': 'req-2',
        'mealType': 'DINNER',
        'eatenAt': '2026-12-16T06:30:00.000Z',
        'menuText': '김치찌개',
        'carbsLevel': null,
        'source': 'APP',
        'recordedAt': '2026-12-16T06:31:00.000Z',
      });
      expect(
        MealForm(
          clientRequestId: 'r',
          mealType: MealType.lunch,
          menu: '  ',
          carbs: CarbsLevel.high,
          eatenAt: _at,
        ).toRequest(recordedAt: _now),
        containsPair('menuText', null),
      );
    });

    test('실험에 넣으면 실험 id를 함께 보내고, 내용 비교 · 새 멱등 키에도 남는다. 끼니를 바꾸면 빠진다', () {
      final form = MealForm(clientRequestId: 'r', mealType: MealType.dinner, eatenAt: _at).withMission(11);

      expect(form.toRequest(recordedAt: _now)['missionId'], 11);
      expect(form.content['missionId'], 11);
      expect(form.withClientRequestId('r2').missionId, 11);
      expect(form.toggleCarbs(CarbsLevel.low).missionId, 11);
      expect(form.copyWith(menu: '국수').missionId, 11);
      expect(form.copyWith(mealType: MealType.lunch).missionId, isNull);
      expect(form.withMission(null).toRequest(recordedAt: _now).containsKey('missionId'), isFalse);
    });

    test('같은 탄수 정도를 다시 누르면 고른 것이 풀린다', () {
      final form = MealForm(clientRequestId: 'r', mealType: MealType.lunch, eatenAt: _at);

      final picked = form.toggleCarbs(CarbsLevel.medium);
      expect(picked.carbs, CarbsLevel.medium);
      expect(picked.toggleCarbs(CarbsLevel.medium).carbs, isNull);
      expect(picked.toggleCarbs(CarbsLevel.high).carbs, CarbsLevel.high);
    });

    test('끼니 기본값은 시간대로: 5~10시 아침, 11~15시 점심, 16~21시 저녁, 그 밖은 간식', () {
      expect(mealTypeFor(DateTime(2026, 12, 16, 5)), MealType.breakfast);
      expect(mealTypeFor(DateTime(2026, 12, 16, 10, 59)), MealType.breakfast);
      expect(mealTypeFor(DateTime(2026, 12, 16, 11)), MealType.lunch);
      expect(mealTypeFor(DateTime(2026, 12, 16, 15, 59)), MealType.lunch);
      expect(mealTypeFor(DateTime(2026, 12, 16, 16)), MealType.dinner);
      expect(mealTypeFor(DateTime(2026, 12, 16, 21, 59)), MealType.dinner);
      expect(mealTypeFor(DateTime(2026, 12, 16, 22)), MealType.snack);
      expect(mealTypeFor(DateTime(2026, 12, 16, 4, 59)), MealType.snack);
    });
  });

  group('운동 입력', () {
    test('기본값은 걷기 · 15분 · 가벼움이고 저장 요청에 담긴다', () {
      final form = ExerciseForm(clientRequestId: 'req-3', startedAt: _at);

      expect(form.toRequest(recordedAt: _now), {
        'clientRequestId': 'req-3',
        'kind': 'WALK',
        'startedAt': '2026-12-16T06:30:00.000Z',
        'durationMin': 15,
        'intensity': 'LIGHT',
        'recordedAt': '2026-12-16T06:31:00.000Z',
      });
    });

    test('시간은 1분 이상이어야 저장할 수 있다 (상한은 서버가 확인)', () {
      final form = ExerciseForm(clientRequestId: 'r', startedAt: _at);

      expect(form.copyWith(durationMin: 0).canSave, isFalse);
      expect(form.copyWith(durationMin: 1).canSave, isTrue);
    });
  });

  group('시각 표시', () {
    final now = DateTime(2026, 12, 16, 15);

    test('오늘 · 어제는 그렇게, 그 전은 "월 일"과 시각', () {
      expect(recordTimeLabel(DateTime(2026, 12, 16, 7, 42), now), '오늘 07:42');
      expect(recordTimeLabel(DateTime(2026, 12, 15, 23, 5), now), '어제 23:05');
      expect(recordTimeLabel(DateTime(2026, 12, 14, 8), now), '12월 14일 08:00');
    });
  });

  group('고치기 (E단계)', () {
    test('혈당: 원래 기록으로 채우고, 수정 요청에는 version과 고친 값', () {
      final form = GlucoseForm.edit(
        GlucoseRecord(
          id: 7,
          valueMgDl: 112,
          measuredAt: DateTime.utc(2026, 12, 16, 6, 30),
          context: GlucoseContext.fasting,
          memo: '아침',
          version: 3,
        ),
      );

      expect(form.recordId, 7);
      expect(form.valueText, '112');
      expect(form.memo, '아침');
      expect(form.copyWith(valueText: '118').toUpdateRequest(), {
        'version': 3,
        'valueMgDl': 118,
        'measuredAt': '2026-12-16T06:30:00.000Z',
        'context': 'FASTING',
        'memo': '아침',
      });
    });

    test('식사: 그램으로 적은 탄수는 그대로 보내고, 탄수 정도를 고르면 그램을 지운다', () {
      final meal = MealItem(
        id: 10,
        version: 2,
        mealType: MealType.lunch,
        eatenAt: DateTime.utc(2026, 12, 16, 3),
        menuText: '사과',
        carbsG: 60,
      );
      final form = MealForm.edit(meal);

      expect(form.toUpdateRequest(), {
        'version': 2,
        'mealType': 'LUNCH',
        'eatenAt': '2026-12-16T03:00:00.000Z',
        'menuText': '사과',
        'carbsG': 60,
        'carbsLevel': null,
      });
      expect(
        form.toggleCarbs(CarbsLevel.low).toUpdateRequest(),
        allOf(containsPair('carbsG', null), containsPair('carbsLevel', 'LOW')),
      );
    });

    test('운동: 원래 값으로 채우고 수정 요청에는 version', () {
      final exercise = ExerciseItem(
        id: 20,
        version: 1,
        kind: ExerciseKind.run,
        startedAt: DateTime.utc(2026, 12, 16, 10),
        durationMin: 25,
        intensity: ExerciseIntensity.moderate,
      );

      expect(ExerciseForm.edit(exercise).toUpdateRequest(), {
        'version': 1,
        'kind': 'RUN',
        'startedAt': '2026-12-16T10:00:00.000Z',
        'durationMin': 25,
        'intensity': 'MODERATE',
      });
    });
  });
}
