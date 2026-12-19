import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import '../../core/theme/gm_colors.dart';
import '../../core/theme/gm_tokens.dart';
import '../insight/insight_widgets.dart';
import '../reward/wallet_api.dart';
import 'mission_api.dart';

/// 실험 화면 틀: 제목 막대, 좌우 여백, 아래 버튼들
class MissionScaffold extends StatelessWidget {
  const MissionScaffold({super.key, required this.title, required this.body, this.buttons = const []});

  final String title;
  final Widget body;
  final List<Widget> buttons;

  @override
  Widget build(BuildContext context) {
    final c = context.colors;
    return Scaffold(
      backgroundColor: c.bg,
      appBar: AppBar(
        backgroundColor: c.bg,
        title: Text(title, style: GmText.title.copyWith(color: c.ink, fontSize: 20)),
      ),
      body: SafeArea(
        top: false,
        child: Padding(
          padding: const EdgeInsets.symmetric(horizontal: GmSpace.s5),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              Expanded(child: body),
              for (final b in buttons) ...[b, const SizedBox(height: GmSpace.s2)],
              const SizedBox(height: GmSpace.s2),
            ],
          ),
        ),
      ),
    );
  }
}

/// 불러오는 중 · 실패(다시 시도) · 값
Widget missionAsync<T>(AsyncValue<T> value, VoidCallback onRetry, Widget Function(T value) builder) => switch (value) {
  AsyncValue(:final value?) => builder(value),
  AsyncValue(:final error?) => InsightError(error: error, onRetry: onRetry),
  _ => const Center(child: CircularProgressIndicator()),
};

/// 실험 상태가 바뀌면 홈 카드 · 지갑을 다시 불러온다
void refreshAfterMissionChange(WidgetRef ref) {
  ref.invalidate(missionListProvider);
  ref.invalidate(walletProvider);
}

/// 흰 카드
class MissionCard extends StatelessWidget {
  const MissionCard({super.key, required this.child});

  final Widget child;

  @override
  Widget build(BuildContext context) => Container(
    padding: const EdgeInsets.all(GmSpace.s4),
    decoration: BoxDecoration(color: context.colors.surface, borderRadius: BorderRadius.circular(GmRadius.lg)),
    child: child,
  );
}

/// 이름 · 값 한 줄
class MissionInfoRow extends StatelessWidget {
  const MissionInfoRow({super.key, required this.label, required this.value});

  final String label;
  final String value;

  @override
  Widget build(BuildContext context) {
    final c = context.colors;
    return Padding(
      padding: const EdgeInsets.symmetric(vertical: GmSpace.s2),
      child: Row(
        children: [
          Text(label, style: GmText.bodySm.copyWith(color: c.inkSoft)),
          const SizedBox(width: GmSpace.s3),
          Expanded(
            child: Text(
              value,
              textAlign: TextAlign.right,
              style: GmText.bodyStrong.copyWith(color: c.ink),
            ),
          ),
        ],
      ),
    );
  }
}
