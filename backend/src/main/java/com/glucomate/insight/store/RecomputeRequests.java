package com.glucomate.insight.store;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.Collection;
import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 재계산 요청 (사용자당 한 줄). requested_at은 첫 요청 시각을 유지하고 last_requested_at은 요청마다 갱신한다. 계산을
 * 마치면 계산 시작 때 읽은 last_requested_at이 그대로일 때만 지운다 (docs/decisions.md).
 */
@Repository
public class RecomputeRequests {

	private final JdbcTemplate jdbc;

	RecomputeRequests(JdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	/** 요청을 남긴다. 이미 있으면 마지막 요청 시각만 바꾼다 */
	@Transactional(propagation = Propagation.REQUIRED)
	public void request(long userId, Instant now) {
		jdbc.update("""
				insert into insight_recompute_requests (user_id, requested_at, last_requested_at) values (?, ?, ?)
				on conflict (user_id) do update set last_requested_at = excluded.last_requested_at""", userId,
				Timestamp.from(now), Timestamp.from(now));
	}

	/** 여러 사용자의 요청을 남기되, 이미 있는 줄은 건드리지 않는다 (하루 1회 전체 재계산) */
	@Transactional
	public void requestAll(Collection<Long> userIds, Instant now) {
		jdbc.batchUpdate("""
				insert into insight_recompute_requests (user_id, requested_at, last_requested_at) values (?, ?, ?)
				on conflict (user_id) do nothing""", userIds.stream()
			.map(id -> new Object[] { id, Timestamp.from(now), Timestamp.from(now) })
			.toList());
	}

	/**
	 * 첫 요청이 cutoff 이전(포함)인 요청 하나를 잠근다. 다른 서버가 잠근 줄은 건너뛴다 (FOR UPDATE SKIP LOCKED). 계산하는
	 * 동안 잠금을 유지하려면 계산과 같은 트랜잭션 안에서 부른다.
	 */
	@Transactional(propagation = Propagation.REQUIRED)
	public Optional<Claim> claimDue(Instant cutoff) {
		return jdbc.query("""
				select user_id, last_requested_at, failures from insight_recompute_requests
				where requested_at <= ? order by requested_at, user_id limit 1 for update skip locked""",
				(rs, row) -> new Claim(rs.getLong(1), rs.getTimestamp(2).toInstant(), rs.getInt(3)),
				Timestamp.from(cutoff))
			.stream()
			.findFirst();
	}

	/**
	 * 계산을 마쳤다. 그사이 새 요청이 없었으면 줄을 지우고 true, 있었으면 첫 요청 시각을 그 새 요청 시각으로 옮겨 다음
	 * 차례에 다시 계산하게 하고 false.
	 */
	@Transactional(propagation = Propagation.REQUIRED)
	public boolean finish(Claim claim) {
		int deleted = jdbc.update("delete from insight_recompute_requests where user_id = ? and last_requested_at = ?",
				claim.userId(), Timestamp.from(claim.lastRequestedAt()));
		if (deleted == 1) {
			return true;
		}
		jdbc.update(
				"update insight_recompute_requests set requested_at = last_requested_at, failures = 0 where user_id = ?",
				claim.userId());
		return false;
	}

	/** 계산이 실패했다. 실패 횟수를 늘리고 첫 요청 시각을 [requestedAt]으로 미룬다 (줄은 남김) */
	@Transactional(propagation = Propagation.REQUIRED)
	public void postpone(Claim claim, Instant requestedAt) {
		jdbc.update("update insight_recompute_requests set requested_at = ?, failures = failures + 1 where user_id = ?",
				Timestamp.from(requestedAt), claim.userId());
	}

	/** @param failures 지금까지 연달아 실패한 횟수 */
	public record Claim(long userId, Instant lastRequestedAt, int failures) {
	}

}
