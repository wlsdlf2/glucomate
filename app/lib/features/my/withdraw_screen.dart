import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import '../../core/api/api_exception.dart';
import '../../core/theme/gm_colors.dart';
import '../../core/theme/gm_tokens.dart';
import '../../core/widgets/gm_button.dart';
import '../../core/widgets/show_error.dart';
import '../auth/auth_providers.dart';

/// 탈퇴 경로
const withdrawPath = '/withdraw';

/// S13 마이 › 탈퇴. 지워지는 것을 알리고 확인을 받은 뒤 지운다. 끝나면 라우터가 로그인 화면으로 옮긴다
class WithdrawScreen extends ConsumerStatefulWidget {
  const WithdrawScreen({super.key});

  @override
  ConsumerState<WithdrawScreen> createState() => _WithdrawScreenState();
}

class _WithdrawScreenState extends ConsumerState<WithdrawScreen> {
  static const _deleted = [
    '혈당 · 식사 · 운동 · 복약 기록',
    '인사이트와 실험 기록',
    '별사탕, 말랑이의 방과 아이템',
    '기본 정보와 알림 설정',
    '이 기기에 남은, 아직 보내지 못한 기록',
  ];

  bool _confirmed = false;
  bool _withdrawing = false;

  Future<void> _withdraw() async {
    setState(() => _withdrawing = true);
    try {
      await ref.read(sessionProvider).withdraw();
    } on ApiException catch (e) {
      if (mounted) showApiError(context, e);
    } finally {
      if (mounted) setState(() => _withdrawing = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final c = context.colors;
    return PopScope(
      canPop: !_withdrawing,
      child: Scaffold(
        key: const Key('screen-withdraw'),
        appBar: AppBar(title: const Text('탈퇴')),
        body: SafeArea(
          top: false,
          child: Padding(
            padding: const EdgeInsets.symmetric(horizontal: GmSpace.s5),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.stretch,
              children: [
                Expanded(
                  child: ListView(
                    padding: const EdgeInsets.only(top: GmSpace.s4),
                    children: [
                      Text('탈퇴하면 모든 기록이 바로 지워져요', style: GmText.title.copyWith(color: c.ink)),
                      const SizedBox(height: GmSpace.s2),
                      Text('지운 기록은 되돌릴 수 없어요.', style: GmText.body.copyWith(color: c.inkSoft)),
                      const SizedBox(height: GmSpace.s4),
                      Container(
                        padding: const EdgeInsets.all(GmSpace.s4),
                        decoration: BoxDecoration(color: c.surface, borderRadius: BorderRadius.circular(GmRadius.lg)),
                        child: Column(
                          crossAxisAlignment: CrossAxisAlignment.start,
                          children: [
                            for (final item in _deleted)
                              Padding(
                                padding: const EdgeInsets.symmetric(vertical: GmSpace.s1),
                                child: Text('· $item', style: GmText.body.copyWith(color: c.ink)),
                              ),
                          ],
                        ),
                      ),
                      const SizedBox(height: GmSpace.s4),
                      Material(
                        color: Colors.transparent,
                        child: CheckboxListTile(
                          key: const Key('withdraw-confirm'),
                          value: _confirmed,
                          onChanged: _withdrawing ? null : (value) => setState(() => _confirmed = value ?? false),
                          controlAffinity: ListTileControlAffinity.leading,
                          contentPadding: EdgeInsets.zero,
                          title: Text('모두 지워지는 것을 확인했어요', style: GmText.body.copyWith(color: c.ink)),
                        ),
                      ),
                    ],
                  ),
                ),
                GmButton.secondary(
                  key: const Key('withdraw-submit'),
                  label: '탈퇴하기',
                  loading: _withdrawing,
                  onPressed: _confirmed ? _withdraw : null,
                ),
                const SizedBox(height: GmSpace.s4),
              ],
            ),
          ),
        ),
      ),
    );
  }
}
