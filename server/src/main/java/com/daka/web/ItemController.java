package com.daka.web;

import com.daka.common.ApiResponse;
import com.daka.common.BizException;
import com.daka.common.Openids;
import com.daka.domain.AppUser;
import com.daka.domain.DakaItem;
import com.daka.dto.Dtos;
import com.daka.service.ItemService;
import com.daka.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/item")
public class ItemController {

    private final ItemService itemService;
    private final UserService userService;

    public ItemController(ItemService itemService, UserService userService) {
        this.itemService = itemService;
        this.userService = userService;
    }

    @GetMapping
    public ApiResponse<List<Dtos.ItemVO>> list(@RequestParam(required = false) String target, HttpServletRequest request) {
        String openid = Openids.from(request);
        String owner = resolveOwner(openid, target);
        return ApiResponse.ok(itemService.list(owner).stream().map(ItemController::toVO).toList());
    }

    @PostMapping
    public ApiResponse<Dtos.ItemVO> create(@RequestBody Dtos.ItemReq req, HttpServletRequest request) {
        String openid = Openids.from(request);
        requireChecker(openid);
        if (req == null || req.name() == null || req.name().isBlank()) {
            throw new BizException("请填写打卡项名称");
        }
        DakaItem draft = itemService.fromRequest(req.name(), req.scheduleType(), req.weekdays(),
                req.coverImage(), req.imageRequired(), req.windowStart(), req.windowEnd());
        return ApiResponse.ok(toVO(itemService.create(openid, draft)));
    }

    @PutMapping("/{id}")
    public ApiResponse<Dtos.ItemVO> update(@PathVariable Long id, @RequestBody Dtos.ItemReq req,
                                           HttpServletRequest request) {
        String openid = Openids.from(request);
        requireChecker(openid);
        DakaItem patch = req == null ? new DakaItem()
                : itemService.fromRequest(req.name(), req.scheduleType(), req.weekdays(),
                req.coverImage(), req.imageRequired(), req.windowStart(), req.windowEnd());
        return ApiResponse.ok(toVO(itemService.update(openid, id, patch)));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id, HttpServletRequest request) {
        String openid = Openids.from(request);
        requireChecker(openid);
        itemService.disable(openid, id);
        return ApiResponse.ok();
    }

    /** 打卡者可看自己的；监管者可看已绑定打卡者的 */
    private String resolveOwner(String me, String target) {
        if (target == null || target.isBlank() || target.equals(me)) {
            return me;
        }
        AppUser user = userService.mustGet(me);
        if (user.getRole() != AppUser.Role.SUPERVISOR) {
            throw new BizException("只能查看自己的打卡项");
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
            throw new BizException("只有打卡者可以管理打卡项");
        }
    }

    static Dtos.ItemVO toVO(DakaItem item) {
        return new Dtos.ItemVO(item.getId(), item.getName(), item.getScheduleType().name(),
                ItemService.parseWeekdays(item.getWeekdays()), Boolean.TRUE.equals(item.getEnabled()),
                item.getCoverImage(), Boolean.TRUE.equals(item.getImageRequired()),
                ItemService.fmtTime(item.getWindowStart()), ItemService.fmtTime(item.getWindowEnd()));
    }
}
