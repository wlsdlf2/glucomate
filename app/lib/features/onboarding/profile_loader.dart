import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import '../../core/theme/gm_colors.dart';
import '../../core/theme/gm_tokens.dart';
import '../auth/auth_providers.dart';
import '../user/user_profile.dart';

/// 프로필을 한 번 불러와 [builder]에 넘긴다. 실패하면 '다시 시도'. [known]이 있으면 불러오지 않고 그 값을 쓴다
class ProfileLoader extends ConsumerStatefulWidget {
  const ProfileLoader({super.key, required this.builder, this.known});

  final UserProfile? known;
  final Widget Function(UserProfile profile) builder;

  @override
  ConsumerState<ProfileLoader> createState() => _ProfileLoaderState();
}

class _ProfileLoaderState extends ConsumerState<ProfileLoader> {
  late Future<UserProfile> _profile = ref.read(userApiProvider).profile();

  void _retry() {
    final next = ref.read(userApiProvider).profile();
    setState(() {
      _profile = next;
    });
  }

  @override
  Widget build(BuildContext context) {
    if (widget.known case final known?) return widget.builder(known);
    return FutureBuilder<UserProfile>(
      future: _profile,
      builder: (context, snapshot) {
        if (snapshot.connectionState != ConnectionState.done) return const Center(child: CircularProgressIndicator());
        if (snapshot.data case final profile?) return widget.builder(profile);
        return Center(
          child: Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              Text('정보를 불러오지 못했어요', style: GmText.body.copyWith(color: context.colors.inkSoft)),
              TextButton(key: const Key('profile-retry'), onPressed: _retry, child: const Text('다시 시도')),
            ],
          ),
        );
      },
    );
  }
}
