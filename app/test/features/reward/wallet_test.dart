import 'package:flutter_test/flutter_test.dart';
import 'package:glucomate/core/api/api_exception.dart';
import 'package:glucomate/features/reward/wallet.dart';

Map<String, dynamic> entryJson(int id, int amount, {String reason = 'FASTING_RECORDED'}) => {
  'id': id,
  'amount': amount,
  'reason': reason,
  'sourceType': 'GLUCOSE',
  'sourceId': 1,
  'localDate': '2026-12-16',
  'createdAt': '2026-12-16T06:00:00Z',
};

Wallet wallet({int balance = 10, int earned = 0, int cap = 15, List<Map<String, dynamic>> recent = const []}) =>
    Wallet.fromJson({
      'balance': balance,
      'today': {'earned': earned, 'dailyCap': cap},
      'recent': recent,
    });

void main() {
  group('지갑', () {
    test('잔액, 오늘 받은 수 · 하루 상한, 최근 지급을 읽는다', () {
      final w = wallet(
        balance: 24,
        earned: 4,
        recent: [
          entryJson(9, 2),
          entryJson(7, 10, reason: 'WELCOME'),
        ],
      );

      expect(w.balance, 24);
      expect(w.earnedToday, 4);
      expect(w.dailyCap, 15);
      expect(w.recent.map((e) => e.id), [9, 7]);
      expect(w.newestId, 9);
    });

    test('지급이 하나도 없으면 마지막 지급 id는 0', () {
      expect(wallet().newestId, 0);
    });
  });

  group('저장 뒤 별사탕 안내', () {
    test('저장 전에 본 지급보다 새 지급이 있으면 그 합을 알린다 (짝 완성 · 주간 목표도 함께)', () {
      final after = wallet(
        recent: [
          entryJson(12, 5, reason: 'WEEKLY_GOAL'),
          entryJson(11, 3),
          entryJson(9, 2),
        ],
      );

      expect(rewardToast(after, baselineId: 9), '별사탕 +8');
    });

    test('새 지급이 없고 오늘 상한에 닿았으면 다 모았다고 알린다', () {
      expect(rewardToast(wallet(earned: 15, recent: [entryJson(9, 2)]), baselineId: 9), '오늘 별사탕은 다 모았어요');
    });

    test('새 지급이 없고 상한도 아니면 알리지 않는다 (간식 · 몰아 적기 등)', () {
      expect(rewardToast(wallet(earned: 4, recent: [entryJson(9, 2)]), baselineId: 9), isNull);
    });
  });

  group('지급 기다리기 (지급은 저장 직후 서버가 따로 처리해 조금 늦게 보인다)', () {
    late List<Duration> sleeps;

    Future<void> sleep(Duration d) async => sleeps.add(d);

    setUp(() => sleeps = []);

    test('새 지급이 보이면 바로 멈추고 안내 문구를 준다', () async {
      final answers = [
        wallet(recent: [entryJson(9, 2)]),
        wallet(recent: [entryJson(10, 2), entryJson(9, 2)]),
      ];
      var calls = 0;

      final text = await watchReward(() async => answers[calls++], baselineId: 9, sleep: sleep);

      expect(text, '별사탕 +2');
      expect(calls, 2);
      expect(sleeps, [rewardPollDelay]);
    });

    test('정해진 횟수까지 새 지급이 없으면 마지막 지갑으로 판단한다', () async {
      var calls = 0;

      final text = await watchReward(
        () async {
          calls++;
          return wallet(earned: 15, recent: [entryJson(9, 2)]);
        },
        baselineId: 9,
        sleep: sleep,
      );

      expect(text, '오늘 별사탕은 다 모았어요');
      expect(calls, rewardPollAttempts);
    });

    test('지갑을 못 불러오면 알리지 않는다 (저장은 이미 끝났으므로)', () async {
      final text = await watchReward(() async => throw const NetworkException(), baselineId: 9, sleep: sleep);

      expect(text, isNull);
    });
  });
}
