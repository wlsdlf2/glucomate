package com.glucomate.insight.web;

import java.time.LocalDate;
import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.glucomate.common.error.CommonErrorCode;
import com.glucomate.common.error.GlucomateException;
import com.glucomate.common.security.CurrentUserId;
import com.glucomate.insight.application.DashboardService;
import com.glucomate.insight.application.DashboardService.DashboardView;
import com.glucomate.insight.application.DashboardService.PeriodType;

@RestController
class DashboardController {

	private final DashboardService dashboards;

	DashboardController(DashboardService dashboards) {
		this.dashboards = dashboards;
	}

	/** @param period week(최근 7일) · month(최근 30일) */
	@GetMapping("/dashboard/summary")
	SummaryResponse summary(@CurrentUserId Long userId, @RequestParam String period) {
		var type = switch (period) {
			case "week" -> PeriodType.WEEK;
			case "month" -> PeriodType.MONTH;
			default -> throw new GlucomateException(CommonErrorCode.VALIDATION_FAILED);
		};
		return SummaryResponse.of(dashboards.summary(userId, type));
	}

	/** @param recordedDays 혈당 · 식사 · 운동을 하나라도 기록한 날 수 */
	record SummaryResponse(LocalDate from, LocalDate to, int days, int recordedDays, FastingResponse fasting,
			PostMealResponse postMeal, MedicationResponse medication) {

		static SummaryResponse of(DashboardView view) {
			var fasting = view.dashboard().fasting();
			var postMeal = view.dashboard().postMeal();
			var targets = view.targets();
			return new SummaryResponse(view.period().from(), view.period().to(), view.period().days(),
					view.dashboard().recordedDays(),
					new FastingResponse(new Target(targets.fastingMin(), targets.fastingMax()), fasting.averageMgDl(),
							fasting.changeMgDl(), fasting.inRangeCount(), fasting.count(),
							fasting.days().stream().map(d -> new Day(d.date(), d.valueMgDl())).toList()),
					new PostMealResponse(new Target(targets.postMealMin(), targets.postMealMax()),
							postMeal.averageMgDl(), postMeal.inRangeCount(), postMeal.count()),
					new MedicationResponse(view.medication().taken(), view.medication().due()));
		}

	}

	record Target(int min, int max) {
	}

	/** @param changeMgDl 앞 기간 평균과의 차이. 어느 한 기간이라도 값이 모자라면 null */
	record FastingResponse(Target target, Integer averageMgDl, Integer changeMgDl, int inRangeCount, int count,
			List<Day> days) {
	}

	record Day(LocalDate date, int valueMgDl) {
	}

	record PostMealResponse(Target target, Integer averageMgDl, int inRangeCount, int count) {
	}

	/** @param due 기간 안의 복약 몫 (오늘 아직 체크하지 않은 것은 빼고) */
	record MedicationResponse(int taken, int due) {
	}

}
