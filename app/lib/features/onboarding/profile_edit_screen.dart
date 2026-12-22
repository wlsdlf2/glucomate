import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import '../../core/api/api_exception.dart';
import '../../core/theme/gm_colors.dart';
import '../../core/theme/gm_tokens.dart';
import '../auth/auth_providers.dart';
import '../user/user_profile.dart';
import 'profile_loader.dart';
import 'profile_step.dart';
import 'routine_step.dart';

/// 마이에서 고치는 프로필 묶음
enum ProfilePart {
  profile('기본 정보'),
  routine('측정 빈도 · 생활 시간');

  const ProfilePart(this.title);

  final String title;
}

const profileEditPath = '/my/profile';
const routineEditPath = '/my/routine';

/// 마이 › 기본 정보 · 생활 시간. 온보딩과 같은 내용을 지금 값으로 열고, 저장하면 닫는다
class ProfileEditScreen extends ConsumerStatefulWidget {
  const ProfileEditScreen({super.key, required this.part});

  final ProfilePart part;

  @override
  ConsumerState<ProfileEditScreen> createState() => _ProfileEditScreenState();
}

class _ProfileEditScreenState extends ConsumerState<ProfileEditScreen> {
  bool _busy = false;

  Future<void> _save(Map<String, dynamic> change) async {
    setState(() => _busy = true);
    try {
      await ref.read(userApiProvider).updateProfile(change);
      if (mounted) Navigator.of(context).pop();
    } on ApiException catch (e) {
      _error(e.message);
    } catch (_) {
      _error('저장하지 못했어요. 잠시 뒤 다시 해 주세요');
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  void _error(String message) {
    if (mounted) ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(message)));
  }

  @override
  Widget build(BuildContext context) {
    final c = context.colors;
    return Scaffold(
      key: Key('screen-${widget.part.name}-edit'),
      backgroundColor: c.bg,
      appBar: AppBar(
        backgroundColor: c.bg,
        title: Text(widget.part.title, style: GmText.title.copyWith(color: c.ink)),
      ),
      body: SafeArea(
        top: false,
        child: Padding(
          padding: const EdgeInsets.symmetric(horizontal: GmSpace.s5),
          child: ProfileLoader(
            builder: (UserProfile profile) => switch (widget.part) {
              ProfilePart.profile => ProfileStep(profile: profile, busy: _busy, onSubmit: _save, submitLabel: '저장'),
              ProfilePart.routine => RoutineStep(profile: profile, busy: _busy, onSubmit: _save, submitLabel: '저장'),
            },
          ),
        ),
      ),
    );
  }
}
