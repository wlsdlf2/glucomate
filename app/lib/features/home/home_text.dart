const _weekdays = ['월요일', '화요일', '수요일', '목요일', '금요일', '토요일', '일요일'];

/// 홈 날짜 제목: "수요일, 12월 16일"
String homeDateLabel(DateTime date) => '${_weekdays[date.weekday - 1]}, ${date.month}월 ${date.day}일';

/// 말랑이 말풍선. 시간대와 공복 기록 여부로 고른다 (행동을 권하는 말만, 수치 평가 없음)
String mallangLine(DateTime now, {required bool fastingDone}) {
  final hour = now.hour;
  if (hour >= 21 || hour < 5) return '오늘도 수고했어!\n푹 쉬자';
  if (hour < 11) return fastingDone ? _usual : '좋은 아침!\n공복 혈당부터 적어 볼까?';
  if (hour < 15) return '점심 먹었어?\n한 줄만 적어줘!';
  if (hour >= 17) return '저녁 먹었어?\n한 줄만 적어줘!';
  return _usual;
}

const _usual = '오늘도 같이\n기록해 보자!';
