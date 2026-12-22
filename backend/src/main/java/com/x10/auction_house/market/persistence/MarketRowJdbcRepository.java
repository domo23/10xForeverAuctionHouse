package com.x10.auction_house.market.persistence;

import com.x10.auction_house.market.domain.CommodityLevel;
import com.x10.auction_house.market.domain.NormalizedAuction;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class MarketRowJdbcRepository {
	private static final int BATCH_SIZE = 1000;
	private static final String[] TIME_LEFT = {"SHORT", "MEDIUM", "LONG", "VERY_LONG"};

	private final JdbcTemplate jdbc;

	// A repeated auction_id within one snapshot keeps the first row.
	public void insertAuctions(long snapshotId, List<NormalizedAuction> rows) {
		jdbc.batchUpdate("""
				INSERT INTO auction_rows
				    (snapshot_id, auction_id, item_id, quantity, buyout_copper, bid_copper, time_left, bonus_id)
				VALUES (?, ?, ?, ?, ?, ?, ?, ?)
				ON CONFLICT (snapshot_id, auction_id) DO NOTHING
				""", rows, BATCH_SIZE, (ps, row) -> {
			ps.setLong(1, snapshotId);
			ps.setLong(2, row.auctionId());
			ps.setInt(3, Math.toIntExact(row.itemId()));
			ps.setInt(4, Math.toIntExact(row.quantity()));
			ps.setObject(5, row.buyoutCopper());
			ps.setObject(6, row.bidCopper());
			ps.setObject(7, timeLeftCode(row.timeLeft()));
			ps.setInt(8, row.bonusId());
		});
	}

	public void insertCommodityLevels(long snapshotId, List<CommodityLevel> levels) {
		jdbc.batchUpdate("""
				INSERT INTO commodity_levels (snapshot_id, item_id, unit_price_copper, quantity, listings)
				VALUES (?, ?, ?, ?, ?)
				""", levels, BATCH_SIZE, (ps, level) -> {
			ps.setLong(1, snapshotId);
			ps.setInt(2, Math.toIntExact(level.itemId()));
			ps.setLong(3, level.unitPriceCopper());
			ps.setInt(4, Math.toIntExact(level.quantity()));
			ps.setInt(5, level.listings());
		});
	}

	public int copyAuctions(long previousSnapshotId, long newSnapshotId) {
		return jdbc.update("""
				INSERT INTO auction_rows
				    (snapshot_id, auction_id, item_id, quantity, buyout_copper, bid_copper, time_left, bonus_id)
				SELECT ?, auction_id, item_id, quantity, buyout_copper, bid_copper, time_left, bonus_id
				FROM auction_rows WHERE snapshot_id = ?
				""", newSnapshotId, previousSnapshotId);
	}

	public int copyCommodityLevels(long previousSnapshotId, long newSnapshotId) {
		return jdbc.update("""
				INSERT INTO commodity_levels (snapshot_id, item_id, unit_price_copper, quantity, listings)
				SELECT ?, item_id, unit_price_copper, quantity, listings
				FROM commodity_levels WHERE snapshot_id = ?
				""", newSnapshotId, previousSnapshotId);
	}

	public List<NormalizedAuction> findAuctions(long snapshotId) {
		return jdbc.query("""
				SELECT auction_id, item_id, quantity, buyout_copper, bid_copper, time_left, bonus_id
				FROM auction_rows WHERE snapshot_id = ?
				""", (rs, rowNum) -> auction(rs), snapshotId);
	}

	public long countAuctions(long snapshotId) {
		return jdbc.queryForObject("SELECT count(*) FROM auction_rows WHERE snapshot_id = ?", Long.class, snapshotId);
	}

	public List<NormalizedAuction> findAuctionsPage(long snapshotId, int limit, long offset) {
		return jdbc.query("""
				SELECT auction_id, item_id, quantity, buyout_copper, bid_copper, time_left, bonus_id
				FROM auction_rows WHERE snapshot_id = ?
				ORDER BY auction_id LIMIT ? OFFSET ?
				""", (rs, rowNum) -> auction(rs), snapshotId, limit, offset);
	}

	public List<CommodityLevel> findCommodityLevels(long snapshotId) {
		return jdbc.query("""
				SELECT item_id, unit_price_copper, quantity, listings
				FROM commodity_levels WHERE snapshot_id = ?
				""", (rs, rowNum) -> new CommodityLevel(rs.getInt("item_id"), rs.getLong("unit_price_copper"),
				rs.getInt("quantity"), rs.getInt("listings")), snapshotId);
	}

	private static NormalizedAuction auction(ResultSet rs) throws SQLException {
		var timeLeft = rs.getObject("time_left", Integer.class);
		return new NormalizedAuction(rs.getLong("auction_id"), rs.getInt("item_id"),
				rs.getInt("quantity"), rs.getObject("buyout_copper", Long.class),
				rs.getObject("bid_copper", Long.class), timeLeft == null ? null : TIME_LEFT[timeLeft],
				rs.getInt("bonus_id"));
	}

	private static Short timeLeftCode(String timeLeft) {
		for (short code = 0; code < TIME_LEFT.length; code++) {
			if (TIME_LEFT[code].equals(timeLeft)) return code;
		}
		return null;
	}
}
