/// 별사탕 지갑 (`GET /wallet`)
class Wallet {
  const Wallet({required this.balance, required this.earnedToday, required this.dailyCap, required this.recent});

  factory Wallet.fromJson(Map<String, dynamic> json) {
    final today = json['today'] as Map<String, dynamic>;
    return Wallet(
      balance: json['balance'] as int,
      earnedToday: today['earned'] as int,
      dailyCap: today['dailyCap'] as int,
      recent: [for (final e in json['recent'] as List) LedgerEntry.fromJson(e as Map<String, dynamic>)],
    );
  }

  final int balance;

  /// 오늘 받은 수 (하루 총 상한에 세는 지급만)
  final int earnedToday;
  final int dailyCap;

  /// 최근 지급, 최근 순
  final List<LedgerEntry> recent;

  /// 지금까지 본 마지막 지급 id (없으면 0). 저장 뒤 새 지급을 가려내는 기준
  int get newestId => recent.isEmpty ? 0 : recent.map((e) => e.id).reduce((a, b) => a > b ? a : b);
}

class LedgerEntry {
  const LedgerEntry({required this.id, required this.amount, required this.reason, this.localDate});

  factory LedgerEntry.fromJson(Map<String, dynamic> json) => LedgerEntry(
    id: json['id'] as int,
    amount: json['amount'] as int,
    reason: json['reason'] as String,
    localDate: json['localDate'] == null ? null : DateTime.parse(json['localDate'] as String),
  );

  final int id;
  final int amount;
  final String reason;

  /// 사용자 현지 날짜
  final DateTime? localDate;

  /// 앱이 모르는 새 이유는 '별사탕'으로 보인다
  String get label => _reasonLabels[reason] ?? '별사탕';

  String get amountLabel => amount > 0 ? '+$amount' : '−${-amount}';
}

const _reasonLabels = {
  'FASTING_RECORDED': '공복 혈당 기록',
  'MEAL_RECORDED': '식사 기록',
  'PAIR_COMPLETED': '식전 · 식후 짝 완성',
  'MEDICATION_CHECKED': '복약 체크',
  'EXERCISE_RECORDED': '운동 기록',
  'MISSION_DAY': '오늘의 실험',
  'MISSION_RESULT': '실험 결과 확인',
  'WEEKLY_GOAL': '주간 목표',
  'WELCOME': '시작 선물',
  'PURCHASE': '방 꾸미기 아이템',
};

/// 별사탕 내역 한 쪽 (`GET /reward-ledger`)
class LedgerPage {
  const LedgerPage({required this.items, required this.nextCursor});

  factory LedgerPage.fromJson(Map<String, dynamic> json) => LedgerPage(
    items: [for (final e in json['items'] as List) LedgerEntry.fromJson(e as Map<String, dynamic>)],
    nextCursor: json['nextCursor'] as String?,
  );

  final List<LedgerEntry> items;

  /// 다음 쪽이 없으면 null
  final String? nextCursor;
}

/// 저장 뒤 지갑을 다시 보는 횟수 · 간격. 지급은 서버가 저장 뒤 따로 처리해 조금 늦게 보인다
const rewardPollAttempts = 4;
const rewardPollDelay = Duration(milliseconds: 500);

/// 저장 뒤 안내: 저장 전에 본 마지막 지급([baselineId])보다 새 지급의 합. 짝 완성 · 주간 목표도 함께 센다.
/// 새 지급이 없으면 오늘 상한에 닿았을 때만 알린다 (간식 · 몰아 적기 등은 알리지 않음)
String? rewardToast(Wallet after, {required int baselineId}) {
  final earned = after.recent.where((e) => e.id > baselineId).fold(0, (sum, e) => sum + e.amount);
  if (earned > 0) return '별사탕 +$earned';
  if (after.earnedToday >= after.dailyCap) return '오늘 별사탕은 다 모았어요';
  return null;
}

/// 새 지급이 보일 때까지 지갑을 몇 번 다시 본다. 못 불러오면 null (저장은 이미 끝났으므로 알리지 않을 뿐)
Future<String?> watchReward(
  Future<Wallet> Function() fetch, {
  required int baselineId,
  Future<void> Function(Duration) sleep = Future<void>.delayed,
}) async {
  try {
    late Wallet last;
    for (var attempt = 1; attempt <= rewardPollAttempts; attempt++) {
      last = await fetch();
      if (last.newestId > baselineId) break;
      if (attempt < rewardPollAttempts) await sleep(rewardPollDelay);
    }
    return rewardToast(last, baselineId: baselineId);
  } on Object {
    return null;
  }
}
