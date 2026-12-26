# 배포

서버 한 대(Oracle Cloud Always Free ARM VM 기준)에 `deploy/compose.yml`로 Caddy · 앱 · PostgreSQL을 띄운다. 다른 곳에 둘 때도 아래의 환경 변수와 지킬 것은 같다.

> 인터넷에 여는 서버는 **`prod` 프로필로만** 띄운다. `local` · `dev` 프로필에는 가짜 로그인이 있어 누구나 아무 계정으로 들어올 수 있다.
> 소셜 로그인은 카카오 · Google · Apple(iOS). Apple 탈퇴 때 토큰 폐기는 `APPLE_*` 키를 넣어야 동작한다.

## 서버 이미지

테스트를 통과한 jar를 그대로 담는다. CI도 PR마다 이미지를 만들어 본다.

```bash
cd backend
./gradlew build
docker build -t glucomate-api .
```

- root가 아닌 사용자로 돌고, 기본 프로필은 `prod`, 포트는 8080
- 상태 확인: `/api/v1/actuator/health`
- 내려갈 때 진행 중인 요청을 최대 20초 기다린다. 강제 종료까지의 시간은 30초 이상으로

## 환경 변수

| 이름 | 필수 | 내용 |
| --- | --- | --- |
| `DB_URL` | 예 | `jdbc:postgresql://호스트:5432/glucomate?sslmode=verify-full` (PostgreSQL 18) |
| `DB_USERNAME` · `DB_PASSWORD` | 예 | |
| `JWT_SECRET` | 예 | 32바이트 이상 무작위 (`openssl rand -base64 48`). 바꾸면 발급된 Access 토큰이 끊김 |
| `PUSH_PROVIDER` | 예 | `fcm`. 푸시 없이 띄울 때만 `fake` |
| `FCM_PROJECT_ID` · `GOOGLE_APPLICATION_CREDENTIALS` | fcm일 때 | 서비스 계정 키 파일 경로. 파일은 이미지에 넣지 않고 실행할 때 연결 |
| `KAKAO_APP_ID` · `GOOGLE_CLIENT_ID` | 아니오 | 기본값이 이 앱의 값 (공개 식별자). 다른 카카오 · Google 프로젝트를 쓸 때만 |
| `APPLE_TEAM_ID` · `APPLE_KEY_ID` · `APPLE_PRIVATE_KEY` · `APPLE_TOKEN_ENCRYPTION_KEY` | 아니오 | Apple Developer 키가 있을 때 넷 다. 일부만 넣으면 서버가 시작하지 않음 |
| `AI_ENABLED` · `AI_CHAT_MODEL` · `OPENAI_API_KEY` | 아니오 | 기본 꺼짐 |

비밀값은 이미지 · 레포가 아니라 실행 환경의 비밀 저장소에 둔다.

## 서버 한 대에 올리기 (`deploy/`)

직접 해야 하는 것 (한 번)

1. Oracle Cloud 가입 (홈 리전 서울 또는 춘천), Ubuntu ARM VM 생성. 부트 볼륨은 저장 암호화가 기본
2. 방화벽에서 80 · 443만 연다 (VCN 보안 목록과 VM의 iptables 둘 다). SSH는 키로만
3. 무료 도메인(예: DuckDNS)의 A 레코드를 VM의 공인 IP로
4. **내 PC에서** 백업용 키를 만들고 공개키만 서버로 보낸다. 개인키는 서버에 두지 않고 따로 백업한다
   ```bash
   gpg --quick-gen-key glucomate-backup rsa4096 encr never
   gpg --armor --export glucomate-backup > backup-public-key.asc
   ```

VM에서

```bash
sudo apt install -y docker.io docker-compose-v2 openjdk-21-jdk-headless gnupg rclone
git clone <레포 주소> glucomate && cd glucomate
(cd backend && ./gradlew bootJar)
cd deploy
cp .env.example .env && chmod 600 .env   # 값을 채운다
docker compose up -d --build --wait
curl https://<도메인>/api/v1/actuator/health
```

`docker` 명령에 권한이 없으면 `sudo usermod -aG docker $USER` 뒤 다시 접속한다.

갱신: `git pull && (cd backend && ./gradlew bootJar) && cd deploy && ./backup.sh && docker compose up -d --build --wait`

### 백업과 복구

```bash
./backup.sh                 # backups/glucomate-<UTC>.dump.gpg
crontab -e                  # 17 19 * * * /home/ubuntu/glucomate/deploy/backup.sh >> /home/ubuntu/backup.log 2>&1
```

- 서버가 사라지면 함께 없어지므로 `rclone config`로 VM 밖 저장소를 만들고 `BACKUP_REMOTE`를 채운다
- 보관은 `BACKUP_KEEP_DAYS`(기본 14일). 탈퇴한 사용자의 자료도 이 기간 동안 백업에 남는다
- 복구: 개인키가 있는 곳에서 풀어 넘긴다. 지금 DB는 이름을 바꿔 남긴다
  ```bash
  ssh 서버 cat glucomate/deploy/backups/파일.dump.gpg | gpg -d | ssh 서버 glucomate/deploy/restore.sh --yes
  ```
- 한 달에 한 번 복구를 시험한다

### 리허설 (2026-12-26, 개발 PC)

`DOMAIN=localhost`, 다른 포트, `PUSH_PROVIDER=fake`로 `deploy/compose.yml`을 띄워 확인했다.

| 확인한 것 | 결과 |
| --- | --- |
| 세 컨테이너 기동 · 마이그레이션 V24까지 · https 상태 확인 · http→https | 됨 |
| Swagger · API 문서 · 가짜 로그인 | 막힘 (404 · 404 · 401) |
| 2MB 본문 · `X-Forwarded-For`를 꾸민 연속 로그인 | 413 · 429 |
| `backup.sh` → 행 삭제 → `restore.sh` | 행이 돌아옴. 깨진 파일이면 지금 DB 유지 |

**확인하지 않은 것:** 실제 VM(ARM) · 도메인 인증서 · FCM · rclone · cron.

## 서버를 둘 때 지킬 것

| 항목 | 이유 |
| --- | --- |
| 8080 포트는 앞단 프록시(로드밸런서)만 닿게 | 프록시가 적은 `X-Forwarded-For`로 IP별 횟수를 센다. 직접 열면 헤더를 꾸며 한도를 피할 수 있다 |
| 프록시는 내부망 주소에서 접속하고 `X-Forwarded-For` · `-Proto`를 보냄 | 내부망(10.x, 172.16~31.x, 192.168.x)에서 온 헤더만 믿는다 |
| TLS는 프록시에서 끝냄 | 앱은 https만 부른다 |
| 서버는 한 대 | 요청 횟수를 서버 메모리에 세고, 알림 · 재계산 주기 작업이 서버마다 돈다. 늘리기 전에 둘 다 손봐야 한다 |
| 프록시 접근 로그에 요청 본문을 남기지 않음 | 건강정보 |
| DB 저장 · 백업 암호화, 매일 백업과 복구 연습 | 건강정보. 탈퇴한 사용자의 자료가 백업에 남는 기간을 처리방침에 적는다 |
| DB는 서버만 접속, 사람의 접속은 기록 | 관리자 접근 최소화 |

스키마는 서버가 시작할 때 Flyway가 바꾼다. 되돌리는 스크립트는 없으니 배포 전에 백업한다.

## 약관을 바꿀 때

1. 앱의 `consentVersion`을 새 날짜로 올려 먼저 배포한다
2. 사용자들이 새 앱을 받은 뒤 서버의 `glucomate.consent.required-versions`를 올린다

순서가 바뀌면 옛 앱 사용자가 동의를 저장하지 못한다.

## Android 릴리스

1. 업로드 키 만들기 (한 번. 잃어버리면 갱신이 번거로우니 따로 보관)
   ```bash
   keytool -genkeypair -v -keystore glucomate-upload.jks -alias upload -keyalg RSA -keysize 4096 -validity 10000
   ```
2. `app/android/key.properties.example`을 `key.properties`로 복사해 채운다 (둘 다 커밋 제외)
3. 빌드
   ```bash
   cd app
   flutter build appbundle --release --dart-define=API_BASE_URL=https://주소/api/v1 \
     --dart-define=TERMS_URL=https://약관주소 --dart-define=PRIVACY_URL=https://처리방침주소
   ```

- `key.properties`가 없으면 서명하지 않은 파일이 나온다 (스토어에 올릴 수 없음)
- `applicationId`는 `com.glucomate`. **처음 올린 뒤에는 바꿀 수 없다**

## iOS 릴리스

Mac의 Xcode와 Apple Developer 계정이 필요하다. 계정이 생기면 Runner의 팀을 지정하고 `flutter build ipa --release --dart-define=API_BASE_URL=...`로 만든다.
