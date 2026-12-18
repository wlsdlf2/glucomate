import 'package:material_ui/material_ui.dart';

import '../api/api_exception.dart';

/// 서버 호출 실패를 아래쪽 안내로 보여 준다. 취소는 보여 주지 않는다.
void showApiError(BuildContext context, ApiException error) {
  if (error is CancelledException) return;
  ScaffoldMessenger.of(context)
    ..hideCurrentSnackBar()
    ..showSnackBar(SnackBar(content: Text(error.message)));
}
