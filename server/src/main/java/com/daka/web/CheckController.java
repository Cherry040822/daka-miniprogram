package com.daka.web;

import com.daka.common.ApiResponse;
import com.daka.common.BizException;
import com.daka.common.Openids;
import com.daka.domain.AppUser;
import com.daka.domain.DakaItem;
import com.daka.domain.DakaRecord;
import com.daka.dto.Dtos;
import com.daka.repo.DakaItemRepository;
import com.daka.service.CheckService;
import com.daka.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/check")
public class CheckController {

    private final CheckService checkService;
    private final UserService userService;
    private final DakaItemRepository itemRepo;

    public CheckController(CheckService checkService, UserService userService, DakaItemRepository itemRepo) {
        this.checkService = checkService;
        this.userService = userService;
        this.itemRepo = itemRepo;
    }

    /** 正式打卡，只接受 itemId 和 note，时间由服务端决定 */
    @PostMapping
    public ApiResponse<Dtos.RecordVO> check(@RequestBody Dtos.CheckReq req, HttpServletRequest request) {
        String openid = Openids.from(request);
        requireChecker(openid);
        DakaRecord r = checkService.check(openid, req.itemId(), req.note(), req.image());
        return ApiResponse.ok(toVO(r, openid));
    }

    /** 补卡，必须指定被补日期，不能是今天或未来 */
    @PostMapping("/makeup")
    public ApiResponse<Dtos.RecordVO> makeup(@RequestBody Dtos.MakeupReq req, HttpServletRequest request) {
        String openid = Openids.from(request);
        requireChecker(openid);
        LocalDate date;
        try {
            date = LocalDate.parse(req.date());
        } catch (DateTimeParseException e) {
            throw new BizException("日期格式应为 yyyy-MM-dd");
        }
        DakaRecord r = checkService.makeup(openid, req.itemId(), date, req.note(), req.image());
        return ApiResponse.ok(toVO(r, openid));
    }

    @GetMapping("/day")
    public ApiResponse<List<Dtos.RecordVO>> day(@RequestParam String date,
                                                @RequestParam(required = false) String target,
                                                HttpServletRequest request) {
        String me = Openids.from(request);
        String owner = resolveOwner(me, target);
        LocalDate d;
        try {
            d = LocalDate.parse(date);
        } catch (DateTimeParseException e) {
            throw new BizException("日期格式应为 yyyy-MM-dd");
        }
        Map<Long, DakaItem> itemMap = itemRepo.findByOwnerOpenidOrderByIdAsc(owner).stream()
                .collect(Collectors.toMap(DakaItem::getId, Function.identity()));
        return ApiResponse.ok(checkService.byDate(owner, d).stream()
                .map(r -> toVO(r, itemMap)).toList());
    }

    @GetMapping("/today")
    public ApiResponse<List<Dtos.RecordVO>> today(HttpServletRequest request) {
        String openid = Openids.from(request);
        return ApiResponse.ok(checkService.today(openid).stream().map(r -> toVO(r, openid)).toList());
    }

    /**
     * 日历视图：返回指定月内每一天的打卡状态，供打卡者和监管者共用。
     * 每天的状态：DONE 全部完成 / PARTIAL 部分完成 / MISSED 有漏卡 / NONE 当天无需打卡
     */
    @GetMapping("/calendar")
    public ApiResponse<List<Dtos.CalendarDay>> calendar(@RequestParam String month,
                                                        @RequestParam(required = false) String target,
                                                        HttpServletRequest request) {
        String me = Openids.from(request);
        String owner = resolveOwner(me, target);
        LocalDate first;
        try {
            first = LocalDate.parse(month + "-01");
        } catch (DateTimeParseException e) {
            throw new BizException("月份格式应为 yyyy-MM");
        }
        return ApiResponse.ok(checkService.calendar(owner, first));
    }

    private String resolveOwner(String me, String target) {
        if (target == null || target.isBlank() || target.equals(me)) {
            return me;
        }
        AppUser user = userService.mustGet(me);
        if (user.getRole() != AppUser.Role.SUPERVISOR) {
            throw new BizException("只能查看自己的记录");
        }
        var binding = userService.activeBindingOfSupervisor(me);
        if (binding == null || !binding.getCheckerOpenid().equals(target)) {
            throw new BizException("未与该用户绑定");
        }
        return target;
    }

    private void requireChecker(String openid) {
        AppUser user = userService.mustGet(openid);
        if (user.getRole() != AppUser.Role.CHECKER) {
            throw new BizException("只有打卡者可以打卡");
        }
    }

    private Dtos.RecordVO toVO(DakaRecord r, String owner) {
        Map<Long, DakaItem> itemMap = itemRepo.findByOwnerOpenidOrderByIdAsc(owner).stream()
                .collect(Collectors.toMap(DakaItem::getId, Function.identity()));
        return toVO(r, itemMap);
    }

    private static final java.time.format.DateTimeFormatter TIME_FMT =
            java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private Dtos.RecordVO toVO(DakaRecord r, Map<Long, DakaItem> itemMap) {
        DakaItem item = itemMap.get(r.getItemId());
        return new Dtos.RecordVO(r.getId(), r.getItemId(),
                item == null ? "已删除" : item.getName(),
                r.getCheckDate().toString(), r.getType().name(), r.getNote(), r.getImage(),
                r.getCreatedAt() == null ? null : r.getCreatedAt().format(TIME_FMT));
    }
}
