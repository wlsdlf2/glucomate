import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';
import 'package:url_launcher/url_launcher.dart';

import '../../core/clock.dart';
import '../../core/theme/gm_colors.dart';
import '../../core/theme/gm_tokens.dart';
import '../../core/widgets/gm_button.dart';
import '../records/timeline_rows.dart';
import 'records_api.dart';

/// 저장한 혈당이 낮거나 매우 높을 때의 안내 (S06 낮은 수치 안내). 기준값과 문구는 출시 전 의료 검토 대상.
/// 수치를 평가하지 않고 할 수 있는 행동만 알려 준다
class SafetyNoticeScreen extends ConsumerWidget {
  const SafetyNoticeScreen({
    super.key,
    required this.notice,
    required this.saved,
    required this.onAgain,
    required this.onDone,
  });

  final SafetyNotice notice;
  final GlucoseSaved saved;

  /// 다시 재기: 새 혈당 기록
  final VoidCallback onAgain;

  /// 확인했어요: 닫기
  final VoidCallback onDone;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final c = context.colors;
    final copy = _copy[notice]!;
    final steps = notice == SafetyNotice.low ? _lowSteps(saved.valueMgDl) : copy.steps;
    final measuredAt = ref.watch(localTimeProvider)(saved.measuredAt);

    return Scaffold(
      backgroundColor: c.bg,
      body: SafeArea(
        child: Padding(
          padding: const EdgeInsets.symmetric(horizontal: GmSpace.s5),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              Expanded(
                child: ListView(
                  children: [
                    const SizedBox(height: GmSpace.s5),
                    Text('방금 기록 · ${formatTime(measuredAt)}', style: GmText.bodySm.copyWith(color: c.inkSoft)),
                    const SizedBox(height: GmSpace.s3),
                    Row(
                      crossAxisAlignment: CrossAxisAlignment.end,
                      children: [
                        Text('${saved.valueMgDl}', style: GmText.numberXl.copyWith(color: c.ink)),
                        const SizedBox(width: GmSpace.s2),
                        Padding(
                          padding: const EdgeInsets.only(bottom: GmSpace.s2),
                          child: Text('mg/dL', style: GmText.body.copyWith(color: c.inkSoft)),
                        ),
                      ],
                    ),
                    const SizedBox(height: GmSpace.s4),
                    Text(copy.heading, style: GmText.title.copyWith(color: c.ink)),
                    Container(
                      margin: const EdgeInsets.only(top: GmSpace.s5),
                      padding: const EdgeInsets.symmetric(horizontal: GmSpace.s4),
                      decoration: BoxDecoration(color: c.surface, borderRadius: BorderRadius.circular(GmRadius.lg)),
                      child: Column(
                        children: [
                          for (final (i, step) in steps.indexed) ...[
                            if (i > 0) Divider(height: 1, color: c.bg),
                            Padding(
                              padding: const EdgeInsets.symmetric(vertical: GmSpace.s4),
                              child: Row(
                                crossAxisAlignment: CrossAxisAlignment.start,
                                children: [
                                  SizedBox(
                                    width: 32,
                                    child: Text('${i + 1}', style: GmText.cardTitle.copyWith(color: c.primary)),
                                  ),
                                  Expanded(
                                    child: Text(step, style: GmText.body.copyWith(color: c.ink)),
                                  ),
                                ],
                              ),
                            ),
                          ],
                        ],
                      ),
                    ),
                    const SizedBox(height: GmSpace.s3),
                    Text(
                      '기준값과 문구는 출시 전 의료 전문가 검토 후 확정해요.',
                      style: GmText.label.copyWith(color: c.inkSoft, fontWeight: FontWeight.w400),
                    ),
                  ],
                ),
              ),
              GmButton.emergency(
                label: '119에 전화하기',
                onPressed: () => launchUrl(Uri(scheme: 'tel', path: '119')),
              ),
              const SizedBox(height: GmSpace.s3),
              Row(
                children: [
                  Expanded(
                    child: GmButton.secondary(label: '다시 재기', onPressed: onAgain),
                  ),
                  const SizedBox(width: GmSpace.s3),
                  Expanded(
                    child: GmButton.secondary(label: '확인했어요', onPressed: onDone),
                  ),
                ],
              ),
              const SizedBox(height: GmSpace.s3),
            ],
          ),
        ),
      ),
    );
  }
}

class _Copy {
  const _Copy(this.heading, this.steps);

  final String heading;
  final List<String> steps;
}

/// 의료 검토 대상 문구 (docs/medical-review.md). 쓰지 않는 말: 예측 · 치료 · 개선 효과 · 위험해요 · 비정상 · 약 용량 · 복용 지시
const _cannotEat = '의식이 흐리거나 스스로 먹기 어려우면 바로 119에 연락하세요. 주변 사람은 음식이나 음료를 먹이지 마세요.';

const _lowFollowUp = [
  '의료진에게 들은 저혈당 대처 방법이 있다면 그대로 따라주세요.',
  '들은 방법이 없고 삼킬 수 있다면, 당분 15g(예: 주스 반 컵, 120mL)을 드세요.',
  '15분 뒤 다시 재고, 여전히 ${SafetyNotice.lowThreshold} 미만이면 한 번 더 드세요.',
];

/// 매우 낮은 값(glucomate.safety.very-low-threshold 미만)이면 119 안내를 먼저 보여 준다
List<String> _lowSteps(int valueMgDl) =>
    valueMgDl < SafetyNotice.veryLowThreshold ? [_cannotEat, ..._lowFollowUp] : [..._lowFollowUp, _cannotEat];

const _copy = {
  SafetyNotice.low: _Copy('평소보다 많이 낮은 수치예요.\n지금 몸 상태를 먼저 살펴주세요.', []),
  SafetyNotice.veryHigh: _Copy('평소보다 많이 높은 수치예요.\n잠시 뒤 다시 재 보세요.', [
    '의식이 흐려지거나, 토하기를 반복하거나, 숨쉬기 힘들면 바로 119에 연락하세요.',
    '잘못 잰 것 같으면 손을 씻고 다시 재보세요.',
    '의료진에게 들은 고혈당 대처 방법이 있다면 그대로 따라주세요.',
    '높은 수치가 계속되거나 몸이 많이 불편하면 의료진과 상담하세요.',
  ]),
};
