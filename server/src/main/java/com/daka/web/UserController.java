package com.daka.web;

import com.daka.common.ApiResponse;
import com.daka.common.BizException;
import com.daka.common.Openids;
import com.daka.domain.AppUser;
import com.daka.domain.Binding;
import com.daka.dto.Dtos;
import com.daka.repo.AppUserRepository;
import com.daka.repo.BindingRepository;
import com.daka.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/user")
public class UserController {

    private final UserService userService;
    private final AppUserRepository userRepo;
    private final BindingRepository bindingRepo;

    public UserController(UserService userService, AppUserRepository userRepo, BindingRepository bindingRepo) {
        this.userService = userService;
        this.userRepo = userRepo;
        this.bindingRepo = bindingRepo;
    }

    @PostMapping("/login")
    public ApiResponse<Dtos.UserInfo> login(@RequestBody(required = false) Dtos.LoginReq req,
                                            HttpServletRequest request) {
        String openid = Openids.from(request);
        String nickname = req == null ? null : req.nickname();
        String role = req == null ? null : req.role();
        AppUser user = userService.loginOrRegister(openid, nickname, role);
        return ApiResponse.ok(toVO(user));
    }

    @GetMapping("/me")
    public ApiResponse<Dtos.UserInfo> me(HttpServletRequest request) {
        String openid = Openids.from(request);
        AppUser user = userService.mustGet(openid);
        return ApiResponse.ok(toVO(user));
    }

    /** 待我确认的绑定申请 */
    @GetMapping("/bind/pending")
    public ApiResponse<List<Dtos.BindingVO>> pending(HttpServletRequest request) {
        String openid = Openids.from(request);
        List<Dtos.BindingVO> list = bindingRepo.findByCheckerOpenidOrSupervisorOpenid(openid, openid).stream()
                .filter(b -> b.getStatus() == Binding.Status.PENDING)
                .filter(b -> !b.getInitiatorOpenid().equals(openid))
                .map(this::toVO)
                .toList();
        return ApiResponse.ok(list);
    }

    @PostMapping("/bind/invite")
    public ApiResponse<Dtos.BindingVO> invite(@RequestBody Dtos.BindReq req, HttpServletRequest request) {
        String openid = Openids.from(request);
        AppUser user = userService.mustGet(openid);
        Binding b = userService.invite(openid, user.getRole().name(), req == null ? null : req.partnerOpenid());
        return ApiResponse.ok(toVO(b));
    }

    @PostMapping("/bind/confirm")
    public ApiResponse<Dtos.BindingVO> confirm(@RequestBody Dtos.BindConfirmReq req, HttpServletRequest request) {
        String openid = Openids.from(request);
        if (req == null || req.bindingId() == null) {
            throw new BizException("缺少 bindingId");
        }
        Binding b = userService.confirm(openid, req.bindingId(), req.accept());
        return ApiResponse.ok(toVO(b));
    }

    private Dtos.UserInfo toVO(AppUser user) {
        String bindStatus = null;
        String partnerNickname = null;
        String partnerOpenid = null;
        Binding active = user.getRole() == AppUser.Role.CHECKER
                ? userService.activeBindingOfChecker(user.getOpenid())
                : userService.activeBindingOfSupervisor(user.getOpenid());
        if (active != null) {
            bindStatus = "ACTIVE";
            partnerOpenid = user.getRole() == AppUser.Role.CHECKER
                    ? active.getSupervisorOpenid() : active.getCheckerOpenid();
            partnerNickname = userRepo.findByOpenid(partnerOpenid)
                    .map(AppUser::getNickname).orElse(null);
        } else {
            boolean hasPending = bindingRepo.findByCheckerOpenidOrSupervisorOpenid(user.getOpenid(), user.getOpenid())
                    .stream().anyMatch(b -> b.getStatus() == Binding.Status.PENDING);
            bindStatus = hasPending ? "PENDING" : "NONE";
        }
        return new Dtos.UserInfo(user.getId(), user.getOpenid(), user.getNickname(),
                user.getRole().name(), bindStatus, partnerNickname, partnerOpenid);
    }

    private Dtos.BindingVO toVO(Binding b) {
        return new Dtos.BindingVO(b.getId(), b.getCheckerOpenid(), b.getSupervisorOpenid(),
                b.getStatus().name(), b.getInitiatorOpenid(),
                userRepo.findByOpenid(b.getCheckerOpenid()).map(AppUser::getNickname).orElse(null),
                userRepo.findByOpenid(b.getSupervisorOpenid()).map(AppUser::getNickname).orElse(null));
    }
}
