import '../outbox/outbox.dart';
import 'timeline.dart';

enum TimelineRowKind { glucose, meal, exercise, waiting, medication }

/// 행을 누르면 고칠 기록
sealed class RecordRef {
  const RecordRef();
}

/// 혈당은 타임라인에 메모 · version이 없는 값(공복 · 짝)도 있어 id와 측정 시각으로 다시 불러온다
class GlucoseRef extends RecordRef {
  const GlucoseRef({required this.id, required this.measuredAt});

  final int id;
  final DateTime measuredAt;

  @override
  bool operator ==(Object other) => other is GlucoseRef && other.id == id && other.measuredAt == measuredAt;

  @override
  int get hashCode => Object.hash(id, measuredAt);
}

class MealRef extends RecordRef {
  const MealRef(this.meal);

  final MealItem meal;
}

class ExerciseRef extends RecordRef {
  const ExerciseRef(this.exercise);

  final ExerciseItem exercise;
}

/// 기록 탭의 한 줄. 시각은 화면에 보일 시각(사용자 타임존)
class TimelineRow {
  const TimelineRow({
    required this.at,
    required this.kind,
    required this.title,
    this.subtitle,
    this.value,
    this.status,
    this.nextDay = false,
    this.ref,
  });

  final DateTime at;
  final TimelineRowKind kind;
  final String title;
  final String? subtitle;

  /// 오른쪽 큰 숫자 (혈당 수치)
  final String? value;

  /// 오른쪽 작은 글자 (예: 대기)
  final String? status;

  /// 다음 날 시각인지 (자정 직전 식사의 식후 알림)
  final bool nextDay;

  /// 누르면 고칠 기록. 대기 행은 없음
  final RecordRef? ref;

  String get time => formatTime(at);
}

String formatTime(DateTime time) => '${time.hour.toString().padLeft(2, '0')}:${time.minute.toString().padLeft(2, '0')}';

/// 타임라인 응답을 시각순 행으로 편다.
///
/// - 공복 값은 맨 위가 아니라 잰 시각에 둔다 (디자인)
/// - 식사의 짝 혈당(식전 · 식후)은 서버가 항목에서 빼므로 그날 잰 것만 행으로 편다. 공복 값과 같은 기록은 한 번만
/// - 식후 혈당이 아직 없고 알림이 예약돼 있으면 알림 시각에 '대기' 행
/// - 같은 시각이면 혈당 → 식사 → 운동
List<TimelineRow> timelineRows(TimelineDay day, {required DateTime Function(DateTime utc) toLocal}) {
  final rows = <TimelineRow>[];
  bool sameDay(DateTime utc) {
    final local = toLocal(utc);
    return local.year == day.date.year && local.month == day.date.month && local.day == day.date.day;
  }

  final fasting = day.fasting;
  if (fasting != null) {
    rows.add(
      _glucoseRow(
        toLocal(fasting.measuredAt),
        GlucoseContext.fasting.label,
        fasting.valueMgDl,
        GlucoseRef(id: fasting.recordId, measuredAt: fasting.measuredAt),
      ),
    );
  }

  for (final item in day.items) {
    switch (item) {
      case MealItem():
        final meal = item.mealType;
        rows.add(
          TimelineRow(
            at: toLocal(item.eatenAt),
            kind: TimelineRowKind.meal,
            title: meal == MealType.snack ? meal.label : '${meal.label} 식사',
            subtitle: _mealSubtitle(item),
            ref: MealRef(item),
          ),
        );
        final before = item.pair?.before;
        if (before != null && before.id != fasting?.recordId && sameDay(before.measuredAt)) {
          rows.add(
            _glucoseRow(
              toLocal(before.measuredAt),
              '${meal.label} 식전 혈당',
              before.valueMgDl,
              GlucoseRef(id: before.id, measuredAt: before.measuredAt),
            ),
          );
        }
        final after = item.pair?.after;
        if (after != null && sameDay(after.measuredAt)) {
          rows.add(
            _glucoseRow(
              toLocal(after.measuredAt),
              '${meal.label} 식후 혈당',
              after.valueMgDl,
              GlucoseRef(id: after.id, measuredAt: after.measuredAt),
              subtitle: '식사 ${_elapsed(after.measuredAt.difference(item.eatenAt))} 뒤',
            ),
          );
        }
        final alarmAt = item.postMealAlarmAt;
        if (after == null && alarmAt != null) {
          final nextDay = !sameDay(alarmAt);
          rows.add(
            TimelineRow(
              at: toLocal(alarmAt),
              kind: TimelineRowKind.waiting,
              title: '${meal.label} 식후 혈당',
              subtitle: nextDay ? '알림 예정 · 내일' : '알림 예정',
              status: '대기',
              nextDay: nextDay,
            ),
          );
        }
      case ExerciseItem():
        rows.add(
          TimelineRow(
            at: toLocal(item.startedAt),
            kind: TimelineRowKind.exercise,
            title: '${item.kind.label} ${item.durationMin}분',
            subtitle: [if (item.afterMeal) '식후 운동', item.intensity.label].join(' · '),
            ref: ExerciseRef(item),
          ),
        );
      case GlucoseItem():
        final crossMidnight = item.pairedMealId != null;
        rows.add(
          _glucoseRow(
            toLocal(item.measuredAt),
            crossMidnight ? GlucoseContext.afterMeal.label : item.context.label,
            item.valueMgDl,
            GlucoseRef(id: item.id, measuredAt: item.measuredAt),
            subtitle: crossMidnight ? '어젯밤 식사 뒤' : null,
          ),
        );
    }
  }

  // 같은 시각이면 혈당 → 식사 → 운동 (대기 행은 맨 뒤). sort는 안정 정렬이 아니라서 처음 순서를 함께 비교한다
  final indexed = rows.indexed.toList()
    ..sort((a, b) {
      final byTime = a.$2.at.compareTo(b.$2.at);
      if (byTime != 0) return byTime;
      final byKind = a.$2.kind.index.compareTo(b.$2.kind.index);
      return byKind != 0 ? byKind : a.$1.compareTo(b.$1);
    });
  return [for (final (_, row) in indexed) row];
}

/// 대기 행 중 가장 이른 알림 시각 안내. 없으면 null
String? alarmNote(List<TimelineRow> rows) {
  final waiting = rows.where((row) => row.kind == TimelineRowKind.waiting);
  if (waiting.isEmpty) return null;
  final first = waiting.first;
  return '식후 혈당은 ${first.nextDay ? '내일 ' : ''}${first.time}에 알려드려요';
}

TimelineRow _glucoseRow(DateTime at, String title, int value, GlucoseRef ref, {String? subtitle}) =>
    TimelineRow(at: at, kind: TimelineRowKind.glucose, title: title, subtitle: subtitle, value: '$value', ref: ref);

String _mealSubtitle(MealItem meal) => [
  if (meal.fromNotification) '알림에서 기록',
  if (meal.needsMenu) '메뉴 추가하기' else meal.menuText!.trim(),
  if (meal.carbsLevel != null) meal.carbsLevel!.label,
  if (meal.carbsG != null) '탄수 ${meal.carbsG}g',
].join(' · ');

String _elapsed(Duration duration) {
  final hours = duration.inHours;
  final minutes = duration.inMinutes % 60;
  if (hours == 0) return '$minutes분';
  return minutes == 0 ? '$hours시간' : '$hours시간 $minutes분';
}

/// 아직 서버에 없는 기록(기기 큐)의 행. 그날 것만, 오른쪽에 '보내는 중' · '보내지 못함'. 누를 수 없다 (고치기는 온라인 기록만)
List<TimelineRow> queuedRows(
  List<OutboxItem> items,
  DateTime date, {
  required DateTime Function(DateTime utc) toLocal,
}) {
  final rows = [
    for (final item in items)
      if (item.kind != OutboxKind.medication) queuedRow(item, toLocal: toLocal),
  ].where((row) => row.at.year == date.year && row.at.month == date.month && row.at.day == date.day).toList();
  rows.sort((a, b) => a.at.compareTo(b.at));
  return rows;
}

TimelineRow queuedRow(OutboxItem item, {required DateTime Function(DateTime utc) toLocal}) {
  final body = item.body;
  final status = item.state == OutboxState.failed ? '보내지 못함' : '보내는 중';
  DateTime at(String key) => toLocal(DateTime.parse(body[key] as String).toUtc());
  switch (item.kind) {
    case OutboxKind.medication:
      // 타임라인에는 넣지 않고 '못 보낸 기록' 화면에서만 보인다. 약 이름은 없다
      return TimelineRow(
        at: at('recordedAt'),
        kind: TimelineRowKind.medication,
        title: '복약 체크',
        value: body['status'] == 'TAKEN' ? '먹었어요' : '못 먹었어요',
        status: status,
      );
    case OutboxKind.glucose:
      return TimelineRow(
        at: at('measuredAt'),
        kind: TimelineRowKind.glucose,
        title: GlucoseContext.of(body['context'] as String).label,
        value: '${body['valueMgDl']}',
        status: status,
      );
    case OutboxKind.meal:
      final meal = MealType.of(body['mealType'] as String);
      final menu = body['menuText'] as String?;
      final carbs = body['carbsLevel'] as String?;
      final subtitle = [if (menu != null && menu.isNotEmpty) menu, if (carbs != null) CarbsLevel.of(carbs).label];
      return TimelineRow(
        at: at('eatenAt'),
        kind: TimelineRowKind.meal,
        title: meal == MealType.snack ? meal.label : '${meal.label} 식사',
        subtitle: subtitle.isEmpty ? null : subtitle.join(' · '),
        status: status,
      );
    case OutboxKind.exercise:
      return TimelineRow(
        at: at('startedAt'),
        kind: TimelineRowKind.exercise,
        title: '${ExerciseKind.of(body['kind'] as String).label} ${body['durationMin']}분',
        subtitle: ExerciseIntensity.of(body['intensity'] as String).label,
        status: status,
      );
  }
}

/// 서버 기록 행 사이에 못 보낸 기록 행을 시각에 맞춰 끼운다 (같은 시각이면 서버 기록 뒤, 서버 행의 순서는 그대로)
List<TimelineRow> withQueuedRows(List<TimelineRow> rows, List<TimelineRow> queued) {
  final merged = List.of(rows);
  for (final row in queued) {
    final index = merged.lastIndexWhere((r) => !r.at.isAfter(row.at));
    merged.insert(index + 1, row);
  }
  return merged;
}
