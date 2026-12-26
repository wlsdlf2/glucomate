import 'package:material_ui/material_ui.dart';

import '../../core/api/api_exception.dart';
import '../../core/theme/gm_colors.dart';
import '../../core/theme/gm_tokens.dart';

/// 모든 인사이트 화면 아래의 고지 문구
const insightNotice = '참고용 정보이며 의료진의 진단이나 지시를 대신하지 않습니다. 차이에는 다른 이유도 있을 수 있어요.';

class InsightNotice extends StatelessWidget {
  const InsightNotice({super.key});

  @override
  Widget build(BuildContext context) {
    return Text(
      insightNotice,
      style: GmText.label.copyWith(color: context.colors.inkSoft, fontWeight: FontWeight.w400),
    );
  }
}

/// 불러오지 못했을 때 문구와 '다시 시도'
class InsightError extends StatelessWidget {
  const InsightError({super.key, required this.error, required this.onRetry});

  final Object error;
  final VoidCallback onRetry;

  @override
  Widget build(BuildContext context) {
    final c = context.colors;
    final message = error is ApiException ? (error as ApiException).message : '불러오지 못했어요.';
    return Center(
      child: Column(
        mainAxisSize: MainAxisSize.min,
        children: [
          Text(
            message,
            textAlign: TextAlign.center,
            style: GmText.body.copyWith(color: c.ink),
          ),
          const SizedBox(height: GmSpace.s3),
          TextButton(onPressed: onRetry, child: const Text('다시 시도')),
        ],
      ),
    );
  }
}

/// 진행 막대 (바탕 위에 채움)
class InsightBarTrack extends StatelessWidget {
  const InsightBarTrack({super.key, required this.fraction, required this.color, required this.track, this.height = 8});

  final double fraction;
  final Color color;
  final Color track;
  final double height;

  @override
  Widget build(BuildContext context) {
    return Container(
      height: height,
      decoration: BoxDecoration(color: track, borderRadius: BorderRadius.circular(height / 2)),
      alignment: Alignment.centerLeft,
      child: FractionallySizedBox(
        widthFactor: fraction.clamp(0, 1),
        child: Container(
          decoration: BoxDecoration(color: color, borderRadius: BorderRadius.circular(height / 2)),
        ),
      ),
    );
  }
}
