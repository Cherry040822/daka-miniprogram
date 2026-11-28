package com.daka.service;

import com.daka.common.BizException;
import com.daka.domain.AppUser;
import com.daka.domain.Binding;
import com.daka.repo.AppUserRepository;
import com.daka.repo.BindingRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
public class UserService {

    private final AppUserRepository userRepo;
    private final BindingRepository bindingRepo;

    public UserService(AppUserRepository userRepo, BindingRepository bindingRepo) {
        this.userRepo = userRepo;
        this.bindingRepo = bindingRepo;
    }

    @Transactional
    public AppUser loginOrRegister(String openid, String nickname, String role) {
        if (openid == null || openid.isBlank()) {
            throw new BizException(401, "缺少 openid");
        }
        AppUser user = userRepo.findByOpenid(openid).orElseGet(() -> {
            if (role == null || (!role.equals("CHECKER") && !role.equals("SUPERVISOR"))) {
                throw new BizException("首次使用请先选择角色");
            }
            AppUser u = new AppUser();
            u.setOpenid(openid);
            u.setRole(AppUser.Role.valueOf(role));
            return u;
        });
        if (nickname != null && !nickname.isBlank()) {
            user.setNickname(nickname);
        }
        return userRepo.save(user);
    }

    public AppUser mustGet(String openid) {
        return userRepo.findByOpenid(openid)
                .orElseThrow(() -> new BizException(401, "用户不存在，请先登录"));
    }

    /** 打卡者当前生效的监管者绑定 */
    public Binding activeBindingOfChecker(String checkerOpenid) {
        return bindingRepo.findFirstByCheckerOpenidAndStatus(checkerOpenid, Binding.Status.ACTIVE).orElse(null);
    }

    /** 监管者当前生效的打卡者绑定 */
    public Binding activeBindingOfSupervisor(String supervisorOpenid) {
        return bindingRepo.findFirstBySupervisorOpenidAndStatus(supervisorOpenid, Binding.Status.ACTIVE).orElse(null);
    }

    @Transactional
    public Binding invite(String myOpenid, String myRole, String partnerOpenid) {
        if (partnerOpenid == null || partnerOpenid.isBlank() || partnerOpenid.equals(myOpenid)) {
            throw new BizException("请填写对方的身份码");
        }
        String checker;
        String supervisor;
        if ("CHECKER".equals(myRole)) {
            checker = myOpenid;
            supervisor = partnerOpenid;
        } else {
            checker = partnerOpenid;
            supervisor = myOpenid;
        }
        AppUser partner = userRepo.findByOpenid(partnerOpenid)
                .orElseThrow(() -> new BizException("对方身份码无效，请确认对方已登录过小程序"));
        String expectRole = "CHECKER".equals(myRole) ? "SUPERVISOR" : "CHECKER";
        if (!partner.getRole().name().equals(expectRole)) {
            throw new BizException("对方角色不是" + ("SUPERVISOR".equals(expectRole) ? "监管者" : "打卡者") + "，无法绑定");
        }
        if (activeBindingOfChecker(checker) != null) {
            throw new BizException("该打卡者已绑定监管者");
        }
        Binding b = bindingRepo.findByCheckerOpenidAndSupervisorOpenid(checker, supervisor)
                .orElseGet(Binding::new);
        b.setCheckerOpenid(checker);
        b.setSupervisorOpenid(supervisor);
        b.setInitiatorOpenid(myOpenid);
        b.setStatus(Binding.Status.PENDING);
        b.setConfirmedAt(null);
        return bindingRepo.save(b);
    }

    @Transactional
    public Binding confirm(String myOpenid, Long bindingId, boolean accept) {
        Binding b = bindingRepo.findById(bindingId)
                .orElseThrow(() -> new BizException("绑定申请不存在"));
        if (b.getInitiatorOpenid().equals(myOpenid)) {
            throw new BizException("不能确认自己发起的申请");
        }
        if (!b.getCheckerOpenid().equals(myOpenid) && !b.getSupervisorOpenid().equals(myOpenid)) {
            throw new BizException("无权处理该申请");
        }
        if (b.getStatus() != Binding.Status.PENDING) {
            throw new BizException("该申请已处理");
        }
        if (accept) {
            if (activeBindingOfChecker(b.getCheckerOpenid()) != null) {
                throw new BizException("该打卡者已绑定监管者");
            }
            if (activeBindingOfSupervisor(b.getSupervisorOpenid()) != null) {
                throw new BizException("该监管者已绑定打卡者");
            }
            b.setStatus(Binding.Status.ACTIVE);
            b.setConfirmedAt(LocalDateTime.now());
        } else {
            b.setStatus(Binding.Status.REJECTED);
        }
        return bindingRepo.save(b);
    }
}
