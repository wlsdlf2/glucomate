-- 끝난 이벤트는 이제 남기지 않는다 (spring.modulith.events.completion-mode: delete). 전에 남은 것을 지운다
DELETE FROM event_publication WHERE completion_date IS NOT NULL;
