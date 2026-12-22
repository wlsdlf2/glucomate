import 'package:dio/dio.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../core/api/api_client.dart';
import '../../core/api/call_api.dart';
import '../../core/connectivity.dart';
import 'mission.dart';

class MissionApi {
  MissionApi(this._dio);

  final Dio _dio;

  /// 오늘 제안 · 진행 중 · 최근 끝난 것 (제안은 조회할 때 서버가 채운다)
  Future<List<Mission>> list() => callApi(() async {
    final response = await _dio.get<Map<String, dynamic>>('/missions');
    return [for (final item in response.data!['items'] as List) Mission.fromJson(item as Map<String, dynamic>)];
  });

  Future<MissionDetail> detail(int id) => callApi(() async {
    final response = await _dio.get<Map<String, dynamic>>('/missions/$id');
    return MissionDetail.fromJson(response.data!);
  });

  Future<Mission> accept(int id) => _post(id, 'accept');

  /// 제안 넘기기 · 진행 중 그만두기
  Future<Mission> dismiss(int id) => _post(id, 'dismiss');

  /// 끝난 실험을 같은 내용으로 한 주 더
  Future<Mission> retry(int id) => _post(id, 'retry');

  /// 처음 보면 서버가 결과 보상을 준다
  Future<MissionResult> result(int id) => callApi(() async {
    final response = await _dio.get<Map<String, dynamic>>('/missions/$id/result');
    return MissionResult.fromJson(response.data!);
  });

  Future<Mission> _post(int id, String action) => callApi(() async {
    final response = await _dio.post<Map<String, dynamic>>('/missions/$id/$action');
    return Mission.fromJson(response.data!);
  });
}

final missionApiProvider = Provider<MissionApi>((ref) => MissionApi(ref.watch(dioProvider)));

/// 실패하면 자동으로 다시 시도하지 않는다 (홈 카드는 숨기고, 화면은 '다시 시도')
final missionListProvider = FutureProvider.autoDispose<List<Mission>>(
  (ref) => loadOnline(ref, () => ref.watch(missionApiProvider).list()),
  retry: (retryCount, error) => null,
);

final missionDetailProvider = FutureProvider.autoDispose.family<MissionDetail, int>(
  (ref, id) => loadOnline(ref, () => ref.watch(missionApiProvider).detail(id)),
  retry: (retryCount, error) => null,
);

final missionResultProvider = FutureProvider.autoDispose.family<MissionResult, int>(
  (ref, id) => loadOnline(ref, () => ref.watch(missionApiProvider).result(id)),
  retry: (retryCount, error) => null,
);

/// 홈 카드에 보일 실험: 결과를 아직 안 본 끝난 것 → 진행 중 → 오늘 제안
Mission? homeMission(List<Mission> missions) {
  for (final pick in <bool Function(Mission)>[
    (m) => m.ended && !m.resultChecked,
    (m) => m.inProgress,
    (m) => m.suggested,
  ]) {
    for (final m in missions) {
      if (pick(m)) return m;
    }
  }
  return null;
}
