import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';
import 'package:url_launcher/url_launcher.dart';

import '../../core/clock.dart';
import '../../core/theme/gm_colors.dart';
import '../../core/theme/gm_tokens.dart';
import '../../core/widgets/gm_button.dart';
import '../records/timeline_rows.dart';
import 'glucose_write_screen.dart';
import 'records_api.dart';

/// 저장한 혈당이 낮거나 매우 높을 때의 안내 (S06 낮은 수치 안내). 기준값과 문구는 출시 전 의료 검토 대상.
/// 수치를 평가하지 않고 할 수 있는 행동만 알려 준다
class SafetyNoticeScreen extends ConsumerWidget {
  const SafetyNoticeScreen({super.key, required this.notice, required this.saved});

  final SafetyNotice notice;
  final GlucoseSaved saved;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final c = context.colors;
    final copy = _copy[notice]!;
    final measuredAt = ref.watch(localTimeProvider)(saved.measuredAt);
    void again() =>
        Navigator.of(context).pushReplacement(MaterialPageRoute<void>(builder: (_) => const GlucoseWriteScreen()));
    void done() => Navigator.of(context).pop();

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
                          for (final (i, step) in copy.steps.indexed) ...[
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
              if (notice == SafetyNotice.low) ...[
                GmButton.emergency(
                  label: '119에 전화하기',
                  onPressed: () => launchUrl(Uri(scheme: 'tel', path: '119')),
                ),
                const SizedBox(height: GmSpace.s3),
              ],
              Row(
                children: [
                  Expanded(
                    child: GmButton.secondary(label: '다시 재기', onPressed: again),
                  ),
                  const SizedBox(width: GmSpace.s3),
                  Expanded(
                    child: GmButton.secondary(label: '확인했어요', onPressed: done),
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

/// 의료 검토 대상 문구 (docs/decisions.md). 쓰지 않는 말: 예측 · 치료 · 개선 효과 · 위험해요 · 비정상 · 약 용량 · 복용 지시
const _copy = {
  SafetyNotice.low: _Copy('평소보다 많이 낮은 수치예요.\n지금 몸 상태를 먼저 살펴주세요.', [
    '의료진에게 들은 저혈당 대처 방법이 있다면 그대로 따라주세요.',
    '잘못 잰 것 같으면 손을 씻고 다시 재보세요.',
    '어지럽거나 식은땀이 나는 등 증상이 심하면 주변에 알리고 도움을 요청하세요.',
  ]),
  SafetyNotice.veryHigh: _Copy('평소보다 많이 높은 수치예요.\n잠시 뒤 다시 재 보세요.', [
    '잘못 잰 것 같으면 손을 씻고 다시 재보세요.',
    '의료진에게 들은 고혈당 대처 방법이 있다면 그대로 따라주세요.',
    '높은 수치가 계속되거나 몸이 많이 불편하면 의료진과 상담하세요.',
  ]),
};
