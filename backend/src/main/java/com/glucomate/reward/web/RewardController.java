package com.glucomate.reward.web;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.glucomate.common.security.CurrentUserId;
import com.glucomate.reward.application.WalletQueryService;
import com.glucomate.reward.application.WalletQueryService.LedgerEntry;

@RestController
class RewardController {

	private final WalletQueryService wallets;

	RewardController(WalletQueryService wallets) {
		this.wallets = wallets;
	}

	/** 잔액, 오늘 받은 수(상한 안) · 하루 상한, 최근 지급. 앱은 기록 저장 뒤 recent에서 그 기록의 지급을 찾아 토스트를 띄운다 */
	@GetMapping("/wallet")
	WalletResponse wallet(@CurrentUserId Long userId) {
		var view = wallets.wallet(userId);
		return new WalletResponse(view.balance(), new Today(view.earnedToday(), view.dailyCap()),
				view.recent().stream().map(Entry::of).toList());
	}

	@GetMapping("/reward-ledger")
	LedgerResponse ledger(@CurrentUserId Long userId, @RequestParam(required = false) String cursor,
			@RequestParam(required = false) Integer size) {
		var page = wallets.ledger(userId, cursor, size);
		return new LedgerResponse(page.items().stream().map(Entry::of).toList(), page.nextCursor());
	}

	record WalletResponse(int balance, Today today, List<Entry> recent) {
	}

	record Today(int earned, int dailyCap) {
	}

	record LedgerResponse(List<Entry> items, String nextCursor) {
	}

	record Entry(long id, int amount, String reason, String sourceType, Long sourceId, LocalDate localDate,
			Instant createdAt) {

		static Entry of(LedgerEntry e) {
			return new Entry(e.id(), e.amount(), e.reason(), e.sourceType(), e.sourceId(), e.localDate(),
					e.createdAt());
		}

	}

}
