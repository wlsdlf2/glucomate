-- 상점 아이템 (시드: 디자인 Shop에 있는 6개). slot_type은 놓일 자리 종류: WALLPAPER · RUG · WALL · FLOOR(왼쪽 · 오른쪽 바닥)
CREATE TABLE room_items
(
    code       VARCHAR(30) PRIMARY KEY,
    kind       VARCHAR(20) NOT NULL CHECK (kind IN ('FURNITURE', 'PLANT', 'DECOR', 'WALLPAPER', 'FLOOR', 'RUG')),
    name       VARCHAR(40) NOT NULL,
    price      INTEGER     NOT NULL CHECK (price > 0),
    slot_type  VARCHAR(20) NOT NULL,
    asset_key  VARCHAR(40) NOT NULL,
    active     BOOLEAN     NOT NULL DEFAULT TRUE,
    sort_order INTEGER     NOT NULL
);

-- 가격: 디자인 기준(몬스테라 20 · 구름 러그 30 · 줄무늬 벽지 45), 디자인에 가격이 없는 셋은 기능 명세의 20~60 안에서 정함 (가정값)
INSERT INTO room_items (code, kind, name, price, slot_type, asset_key, sort_order)
VALUES ('PLANT_MONSTERA', 'PLANT', '몬스테라 화분', 20, 'FLOOR', 'plant_monstera', 10),
       ('RUG_CLOUD', 'RUG', '구름 러그', 30, 'RUG', 'rug_cloud', 20),
       ('WALLPAPER_STRIPE', 'WALLPAPER', '줄무늬 벽지', 45, 'WALLPAPER', 'wallpaper_stripe', 30),
       ('FRAME_STAR', 'DECOR', '별 액자', 25, 'WALL', 'frame_star', 40),
       ('CUSHION', 'FURNITURE', '쿠션', 25, 'FLOOR', 'cushion', 50),
       ('LAMP_STAND', 'FURNITURE', '스탠드 조명', 35, 'FLOOR', 'lamp_stand', 60);

-- 구매 원장 행의 detail에 아이템 코드를 남기므로 코드 길이(30)만큼 넓힌다
ALTER TABLE reward_ledger ALTER COLUMN detail TYPE VARCHAR(30);

-- 가진 아이템: 같은 아이템은 한 번만
CREATE TABLE user_items
(
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id     BIGINT                   NOT NULL REFERENCES users (id),
    item_code   VARCHAR(30)              NOT NULL REFERENCES room_items (code),
    ledger_id   BIGINT                   NOT NULL REFERENCES reward_ledger (id),
    acquired_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uq_user_items UNIQUE (user_id, item_code)
);

-- 방 배치: 슬롯마다 하나, 한 아이템은 한 자리에만
CREATE TABLE room_placements
(
    user_id    BIGINT                   NOT NULL REFERENCES users (id),
    slot       VARCHAR(20)              NOT NULL,
    item_code  VARCHAR(30)              NOT NULL REFERENCES room_items (code),
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    PRIMARY KEY (user_id, slot),
    CONSTRAINT uq_room_placements_item UNIQUE (user_id, item_code)
);
