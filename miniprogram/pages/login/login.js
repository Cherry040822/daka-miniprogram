const { request } = require('../../utils/request');

Page({
  data: {
    nickname: '',
    role: '',
    submitting: false
  },

  onNickname(e) {
    this.setData({ nickname: e.detail.value });
  },

  onPickRole(e) {
    this.setData({ role: e.currentTarget.dataset.role });
  },

  onSubmit() {
    const { nickname, role } = this.data;
    if (!nickname || !nickname.trim()) {
      wx.showToast({ title: '请填写昵称', icon: 'none' });
      return;
    }
    if (!role) {
      wx.showToast({ title: '请选择角色', icon: 'none' });
      return;
    }
    this.setData({ submitting: true });
    getApp()
      .login({ nickname: nickname.trim(), role })
      .then((user) => {
        wx.setStorageSync('nickname', nickname.trim());
        if (user.bindStatus === 'ACTIVE') {
          wx.reLaunch({ url: '/pages/index/index' });
        } else {
          wx.reLaunch({ url: '/pages/bind/bind' });
        }
      })
      .catch(() => {
        wx.showToast({ title: '注册失败，请重试', icon: 'none' });
      })
      .finally(() => {
        this.setData({ submitting: false });
      });
  }
});
