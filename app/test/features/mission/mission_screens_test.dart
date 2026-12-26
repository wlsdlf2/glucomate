import 'package:flutter_test/flutter_test.dart';
import 'package:glucomate/core/api/api_exception.dart';
import 'package:glucomate/features/mission/mission.dart';
import 'package:glucomate/features/mission/mission_progress_screen.dart';
import 'package:glucomate/features/mission/mission_result_screen.dart';
import 'package:glucomate/features/mission/mission_suggest_screen.dart';
import 'package:material_ui/material_ui.dart';
import 'package:mocktail/mocktail.dart';

import '../../support/screen_harness.dart';
import 'mission_fixture.dart';

const _notice = '참고용 정보이며 의료진의 진단이나 지시를 대신하지 않습니다. 차이에는 다른 이유도 있을 수 있어요.';

void main() {
  late MockMissionApi api;

  setUp(() => api = MockMissionApi());

  group('제안', () {
    final second = missionJson(
      id: 12,
      templateCode: 'M-06',
      title: '일어나서 공복 혈당을 재 보면 어떨까?',
      reason: '기록이 쌓이면 내 기록에 맞춘 실험을 골라 드려요',
      linksMeal: false,
      comparison: 'HABIT',
      targetMealType: null,
      baseline: null,
      insightId: null,
    );

    void stubSuggestions() => when(() => api.list()).thenAnswer(
      (_) async => [Mission.fromJson(missionJson()), Mission.fromJson(second), Mission.fromJson(inProgressJson(id: 9))],
    );

    testWidgets('근거 · 제목 · 별사탕 · 기간 · 목표 · 비교 기준 · 하는 법', (tester) async {
      stubSuggestions();

      await pumpScreen(tester, const MissionSuggestScreen(), missionApi: api);

      expect(find.text('저녁 뒤 혈당이 가장 많이 오른다는 기록에서 골랐어요'), findsOneWidget);
      expect(find.text('저녁 탄수화물을 한 단계 줄이면 내 혈당은 어떨까?'), findsOneWidget);
      expect(find.text('하는 날마다 +3'), findsOneWidget);
      expect(find.text('결과 보면 +10'), findsOneWidget);
      expect(find.text('7일 · 12월 22일까지'), findsOneWidget);
      expect(find.text('3번만 해보기'), findsOneWidget);
      expect(find.text('평소 저녁 평균 +62'), findsOneWidget);
      expect(find.textContaining('‘실험에 넣기’만 체크하면 돼요'), findsOneWidget);
    });

    testWidgets('다른 실험 보기는 다음 제안으로, 마지막 다음은 처음으로', (tester) async {
      stubSuggestions();
      await pumpScreen(tester, const MissionSuggestScreen(), missionApi: api);

      await tester.tap(find.text('다른 실험 보기'));
      await tester.pumpAndSettle();
      expect(find.text('일어나서 공복 혈당을 재 보면 어떨까?'), findsOneWidget);
      expect(find.text('비교 기준'), findsNothing);

      await tester.tap(find.text('다른 실험 보기'));
      await tester.pumpAndSettle();
      expect(find.text('저녁 탄수화물을 한 단계 줄이면 내 혈당은 어떨까?'), findsOneWidget);
    });

    testWidgets('이번 주에 해볼게요: 수락하고 진행 화면으로 바꾼다', (tester) async {
      stubSuggestions();
      when(() => api.accept(11)).thenAnswer((_) async => Mission.fromJson(inProgressJson()));
      when(() => api.detail(11)).thenAnswer((_) async => MissionDetail.fromJson(detailJson()));
      await pumpScreen(tester, const MissionSuggestScreen(), missionApi: api);

      await tester.tap(find.text('이번 주에 해볼게요'));
      await tester.pumpAndSettle();

      verify(() => api.accept(11)).called(1);
      expect(find.text('실험 진행'), findsOneWidget);
    });

    testWidgets('진행 중 실험이 가득 찼으면 서버 안내', (tester) async {
      stubSuggestions();
      when(() => api.accept(11)).thenThrow(
        const ServerException(statusCode: 409, code: 'MISSION_LIMIT_EXCEEDED', message: '동시에 할 수 있는 실험 수를 넘었어요.'),
      );
      await pumpScreen(tester, const MissionSuggestScreen(), missionApi: api);

      await tester.tap(find.text('이번 주에 해볼게요'));
      await tester.pumpAndSettle();

      expect(find.text('동시에 할 수 있는 실험 수를 넘었어요.'), findsOneWidget);
    });

    testWidgets('이번 주는 쉴게요: 오늘 제안을 모두 넘기고 닫는다', (tester) async {
      stubSuggestions();
      when(() => api.dismiss(any())).thenAnswer((_) async => Mission.fromJson(missionJson(status: 'DISMISSED')));
      await pumpScreen(tester, const MissionSuggestScreen(), missionApi: api, pushed: true);

      await tester.tap(find.text('이번 주는 쉴게요'));
      await tester.pumpAndSettle();

      verify(() => api.dismiss(11)).called(1);
      verify(() => api.dismiss(12)).called(1);
      verifyNever(() => api.dismiss(9));
      expect(find.byKey(const Key('opener')), findsOneWidget);
    });

    testWidgets('쉬기가 중간에 실패해도 목록을 다시 불러온다', (tester) async {
      stubSuggestions();
      when(() => api.dismiss(11)).thenAnswer((_) async => Mission.fromJson(missionJson(status: 'DISMISSED')));
      when(() => api.dismiss(12)).thenThrow(const NetworkException());
      await pumpScreen(tester, const MissionSuggestScreen(), missionApi: api);
      clearInteractions(api);
      stubSuggestions();

      await tester.tap(find.text('이번 주는 쉴게요'));
      await tester.pumpAndSettle();

      verify(() => api.list()).called(1);
      expect(find.text('인터넷 연결을 확인해 주세요.'), findsOneWidget);
    });

    testWidgets('제안이 없으면 안내', (tester) async {
      when(() => api.list()).thenAnswer((_) async => []);

      await pumpScreen(tester, const MissionSuggestScreen(), missionApi: api);

      expect(find.text('오늘은 새 실험 제안이 없어요'), findsOneWidget);
    });
  });

  group('진행', () {
    testWidgets('며칠째 · 횟수 · 제목, 요일별 했어요 · 오늘, 실험한 식사와 상승폭, 남은 횟수', (tester) async {
      when(() => api.detail(11)).thenAnswer((_) async => MissionDetail.fromJson(detailJson()));

      await pumpScreen(tester, const MissionProgressScreen(id: 11), missionApi: api);

      expect(find.text('이번 주 실험 · 3일째'), findsOneWidget);
      expect(find.text('3번 중 2번 했어요'), findsOneWidget);
      expect(find.text('저녁 탄수화물을 한 단계 줄이면 내 혈당은 어떨까?'), findsOneWidget);
      for (final day in ['월', '화', '수', '목', '금', '토', '일']) {
        expect(find.text(day), findsOneWidget, reason: day);
      }
      expect(find.text('했어요'), findsNWidgets(2));
      expect(find.text('오늘'), findsOneWidget);
      expect(find.text('실험한 저녁'), findsOneWidget);
      expect(find.text('12월 14일 월'), findsOneWidget);
      expect(find.text('닭가슴살 샐러드, 밥 반 공기'), findsOneWidget);
      expect(find.text('+39'), findsOneWidget);
      expect(find.text('메뉴 없음'), findsOneWidget);
      expect(find.text('한 번 더 하면 목표를 채워요.'), findsOneWidget);
      expect(find.textContaining('별사탕이에요'), findsNothing);
    });

    testWidgets('실험 그만두기는 한 번 더 묻고 그만둔다', (tester) async {
      when(() => api.detail(11)).thenAnswer((_) async => MissionDetail.fromJson(detailJson()));
      when(() => api.dismiss(11)).thenAnswer((_) async => Mission.fromJson(missionJson(status: 'DISMISSED')));
      await pumpScreen(tester, const MissionProgressScreen(id: 11), missionApi: api, pushed: true);

      await tester.tap(find.text('실험 그만두기'));
      await tester.pumpAndSettle();
      expect(find.text('이번 실험을 그만둘까요?'), findsOneWidget);
      await tester.tap(find.text('그만두기'));
      await tester.pumpAndSettle();

      verify(() => api.dismiss(11)).called(1);
      expect(find.byKey(const Key('opener')), findsOneWidget);
    });

    testWidgets('끝난 실험이면 결과 보기', (tester) async {
      when(() => api.detail(11)).thenAnswer(
        (_) async => MissionDetail.fromJson(
          detailJson(
            mission: missionJson(status: 'COMPLETED', successCount: 3, startDate: '2026-12-14', endDate: '2026-12-20'),
          ),
        ),
      );

      await pumpScreen(tester, const MissionProgressScreen(id: 11), missionApi: api);

      expect(find.text('결과 보기'), findsOneWidget);
      expect(find.text('실험 그만두기'), findsNothing);
    });
  });

  group('결과', () {
    testWidgets('머리말 · 제목 · 서버 문구 · 평소와 이번 주 값 · 표본 적음 안내 · 고지 문구', (tester) async {
      when(() => api.result(11)).thenAnswer((_) async => MissionResult.fromJson(resultJson()));
      when(() => api.detail(11))
          .thenAnswer((_) async => MissionDetail.fromJson(detailJson(mission: missionJson(status: 'COMPLETED'))));

      await pumpScreen(tester, const MissionResultScreen(id: 11), missionApi: api);

      expect(find.text('3번 모두 해냈어!'), findsOneWidget);
      expect(find.text('저녁 탄수화물을 한 단계 줄이면 내 혈당은 어떨까?'), findsOneWidget);
      expect(find.text('아직 차이를 말하기 어려워요'), findsOneWidget);
      expect(find.text('+62'), findsOneWidget);
      expect(find.text('+41'), findsOneWidget);
      expect(find.text('실험 전 30일 · 8건'), findsOneWidget);
      expect(find.textContaining('우연일 수도 있어요'), findsOneWidget);
      expect(find.text(_notice), findsOneWidget);
    });

    testWidgets('한 주 더 해보기: 같은 실험을 다시 시작하고 진행 화면으로', (tester) async {
      when(() => api.result(11)).thenAnswer((_) async => MissionResult.fromJson(resultJson()));
      when(() => api.detail(11))
          .thenAnswer((_) async => MissionDetail.fromJson(detailJson(mission: missionJson(status: 'COMPLETED'))));
      when(() => api.retry(11)).thenAnswer((_) async => Mission.fromJson(inProgressJson(id: 20, successCount: 0)));
      when(
        () => api.detail(20),
      ).thenAnswer((_) async => MissionDetail.fromJson(detailJson(mission: inProgressJson(id: 20, successCount: 0))));

      await pumpScreen(tester, const MissionResultScreen(id: 11), missionApi: api);
      await tester.tap(find.text('한 주 더 해보기'));
      await tester.pumpAndSettle();

      verify(() => api.retry(11)).called(1);
      expect(find.text('실험 진행'), findsOneWidget);
    });
  });
}
