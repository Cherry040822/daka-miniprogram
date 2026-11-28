package com.daka.web;

import com.daka.common.ApiResponse;
import com.daka.common.BizException;
import com.daka.common.Openids;
import com.daka.domain.AppUser;
import com.daka.dto.StatsDtos;
import com.daka.service.StatsService;
import com.daka.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;

@RestController
@RequestMapping("/api/stats")
public class StatsController {

    private final StatsService statsService;
    private final UserService userService;

    public StatsController(StatsService statsService, UserService userService) {
        this.statsService = statsService;
        this.userService = userService;
    }

    @GetMapping
    public ApiResponse<StatsDtos.StatsVO> stats(@RequestParam(required = false) String start,
                                                @RequestParam(required = false) String end,
                                                @RequestParam(required = false) String target,
                                                HttpServletRequest request) {
        String me = Openids.from(request);
        String owner = resolveOwner(me, target);
        LocalDate s = parseDate(start, LocalDate.now().minusDays(29));
        LocalDate e = parseDate(end, LocalDate.now());
        return ApiResponse.ok(statsService.stats(owner, s, e));
    }

    private String resolveOwner(String me, String target) {
        if (target == null || target.isBlank() || target.equals(me)) {
            return me;
        }
        AppUser user = userService.mustGet(me);
        if (user.getRole() != AppUser.Role.SUPERVISOR) {
            throw new BizException("只能查看自己的统计");
        }
        var binding = userService.activeBindingOfSupervisor(me);
        if (binding == null || !binding.getCheckerOpenid().equals(target)) {
            throw new BizException("未与该用户绑定");
        }
        return target;
    }

    private LocalDate parseDate(String s, LocalDate def) {
        if (s == null || s.isBlank()) {
            return def;
        }
        try {
            return LocalDate.parse(s);
        } catch (DateTimeParseException e) {
            throw new BizException("日期格式应为 yyyy-MM-dd");
        }
    }
}
