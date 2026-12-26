-- Apple 로그인의 refresh token (AES-GCM 암호문). 탈퇴할 때 Apple에 폐기를 요청하는 데만 쓴다
ALTER TABLE auth_accounts ADD COLUMN apple_refresh_token TEXT;
