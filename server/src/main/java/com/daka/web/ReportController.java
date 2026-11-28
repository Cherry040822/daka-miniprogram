package com.daka.web;

import com.daka.common.ApiResponse;
import com.daka.common.BizException;
import com.daka.common.Openids;
import com.daka.domain.AppUser;
import com.daka.domain.DailyReport;
import com.daka.service.ReportService;
import com.daka.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;

@RestController
@RequestMapping("/api/report")
public class ReportController {

    private final ReportService reportService;
    private final UserService userService;

    public ReportController(ReportService reportService, UserService userService) {
        this.reportService = reportService;
        this.userService = userService;
    }

    /** 监管者看绑定打卡者的日报 */
    @GetMapping("/supervised")
    public ApiResponse<List<DailyReport>> supervised(HttpServletRequest request) {
        String openid = Openids.from(request);
        AppUser user = userService.mustGet(openid);
        if (user.getRole() != AppUser.Role.SUPERVISOR) {
            throw new BizException("只有监管者可以查看日报");
        }
        return ApiResponse.ok(reportService.listForSupervisor(openid));
    }

    /** 打卡者看自己的日报 */
    @GetMapping("/mine")
    public ApiResponse<List<DailyReport>> mine(HttpServletRequest request) {
        String openid = Openids.from(request);
        return ApiResponse.ok(reportService.listForChecker(openid));
    }

    /** 手动触发某天结算，便于首次上线补历史、联调测试 */
    @PostMapping("/settle")
    public ApiResponse<String> settle(@RequestParam String date, HttpServletRequest request) {
        String openid = Openids.from(request);
        AppUser user = userService.mustGet(openid);
        if (user.getRole() != AppUser.Role.SUPERVISOR) {
            throw new BizException("只有监管者可以触发结算");
        }
        LocalDate d;
        try {
            d = LocalDate.parse(date);
        } catch (DateTimeParseException e) {
            throw new BizException("日期格式应为 yyyy-MM-dd");
        }
        if (d.isAfter(LocalDate.now())) {
            throw new BizException("不能结算未来日期");
        }
        int n = reportService.generateForDate(d);
        return ApiResponse.ok("已生成 " + n + " 份日报");
    }
}
