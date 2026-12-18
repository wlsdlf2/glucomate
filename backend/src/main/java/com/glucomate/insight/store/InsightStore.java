package com.glucomate.insight.store;

import java.sql.Date;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

import com.glucomate.insight.domain.InsightGroup;
import com.glucomate.insight.domain.InsightResult;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * insights 표. 비교 그룹(payload)은 jsonb라 JDBC로 다룬다.
 */
@Repository
public class InsightStore {

	private static final TypeReference<List<InsightGroup>> GROUPS = new TypeReference<>() {
	};

	private final JdbcTemplate jdbc;

	private final JsonMapper json;

	InsightStore(JdbcTemplate jdbc, JsonMapper json) {
		this.jdbc = jdbc;
		this.json = json;
		this.rows = (rs, row) -> mapRow(rs);
	}

	private final RowMapper<StoredInsight> rows;

	private StoredInsight mapRow(java.sql.ResultSet rs) throws java.sql.SQLException {
		return new StoredInsight(rs.getLong("id"),
			rs.getLong("user_id"), rs.getString("type"), rs.getString("subject_key"), rs.getString("headline"),
			json.readValue(rs.getString("payload"), GROUPS), rs.getInt("sample_size"),
			rs.getDate("period_start").toLocalDate(), rs.getDate("period_end").toLocalDate(),
			rs.getTimestamp("activated_at").toInstant(), rs.getTimestamp("computed_at").toInstant());
	}

	public List<StoredInsight> findActive(long userId) {
		return jdbc.query("select * from insights where user_id = ? and is_active order by type, subject_key", rows,
				userId);
	}

	/** 그 사용자의 활성 인사이트 하나 (없으면 null) */
	public StoredInsight findActive(long userId, long id) {
		return jdbc.query("select * from insights where id = ? and user_id = ? and is_active", rows, id, userId)
			.stream()
			.findFirst()
			.orElse(null);
	}

	public List<Long> usersWithActiveInsights() {
		return jdbc.queryForList("select distinct user_id from insights where is_active", Long.class);
	}

	/** 새 활성 결과를 저장하고 ID를 돌려준다 */
	public long insert(long userId, InsightResult result, Instant activatedAt, Instant now) {
		var keys = new GeneratedKeyHolder();
		jdbc.update(connection -> {
			var ps = connection.prepareStatement("""
					insert into insights (user_id, type, subject_key, headline, payload, sample_size, period_start,
					                      period_end, is_active, activated_at, computed_at)
					values (?, ?, ?, ?, ?::jsonb, ?, ?, ?, true, ?, ?)""", new String[] { "id" });
			ps.setLong(1, userId);
			ps.setString(2, result.type().code());
			ps.setString(3, result.subjectKey());
			ps.setString(4, result.headline());
			ps.setString(5, json.writeValueAsString(result.groups()));
			ps.setInt(6, result.sampleSize());
			ps.setDate(7, Date.valueOf(result.periodStart()));
			ps.setDate(8, Date.valueOf(result.periodEnd()));
			ps.setTimestamp(9, Timestamp.from(activatedAt));
			ps.setTimestamp(10, Timestamp.from(now));
			return ps;
		}, keys);
		return keys.getKey().longValue();
	}

	public void deactivate(long id) {
		jdbc.update("update insights set is_active = false where id = ?", id);
	}

	/** 내용은 같고 기간만 밀렸을 때 (날이 바뀜) */
	public void movePeriod(long id, LocalDate start, LocalDate end, Instant now) {
		jdbc.update("update insights set period_start = ?, period_end = ?, computed_at = ? where id = ?",
				Date.valueOf(start), Date.valueOf(end), Timestamp.from(now), id);
	}

	public record StoredInsight(long id, long userId, String type, String subjectKey, String headline,
			List<InsightGroup> groups, int sampleSize, LocalDate periodStart, LocalDate periodEnd,
			Instant activatedAt, Instant computedAt) {

		/** 기간을 빼고 같은 결과인지 */
		public boolean sameContentAs(InsightResult result) {
			return headline.equals(result.headline()) && groups.equals(result.groups())
					&& sampleSize == result.sampleSize();
		}

	}

}
