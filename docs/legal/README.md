# 약관 · 처리방침 초안

| 문서 | 상태 |
| --- | --- |
| [이용약관](terms-draft.md) | 초안 (법률 검토 전) |
| [개인정보 처리방침](privacy-policy-draft.md) | 초안 (법률 검토 전) |

## 게시 전에 할 일

1. 각 문서의 `[확인 필요]`를 채우고 법률 검토를 받는다
2. 누구나 열 수 있는 웹 주소에 게시한다 (스토어 등록에도 필요)
3. 앱을 빌드할 때 `--dart-define=TERMS_URL=…` · `PRIVACY_URL=…`(https)을 넣는다. 넣으면 동의 화면과 마이 › 동의 관리에 전문 링크가 보인다
4. `consentVersion`과 `glucomate.consent.required-versions`를 시행일에 맞춘다 (`docs/deploy.md` "약관을 바꿀 때")
