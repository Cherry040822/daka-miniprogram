const { request } = require('../../utils/request');

Page({
  data: {
    user: null,
    pending: [],
    partnerCode: '',
    myCode: '',
    myRoleText: ''
  },

  onShow() {
    const app = getApp();
    app.login().then((user) => {
      this.setData({
        user,
        myCode: user.openid,
        myRoleText: user.role === 'CHECKER' ? '打卡者' : '监管者'
      });
      this.loadPending();
    }).catch(() => {
      wx.reLaunch({ url: '/pages/login/login' });
    });
  },

  loadPending() {
    request({ path: '/api/user/bind/pending' })
      .then((list) => this.setData({ pending: list || [] }))
      .catch(() => {});
  },

  onPartnerCode(e) {
    this.setData({ partnerCode: e.detail.value });
  },

  copyMyCode() {
    wx.setClipboardData({ data: this.data.myCode });
  },

  invite() {
    const code = (this.data.partnerCode || '').trim();
    if (!code) {
      wx.showToast({ title: '请填写对方身份码', icon: 'none' });
      return;
    }
    request({
      path: '/api/user/bind/invite',
      method: 'POST',
      data: { partnerOpenid: code },
      showLoading: true
    }).then(() => {
      wx.showToast({ title: '已发送，等待对方确认', icon: 'none' });
      this.setData({ partnerCode: '' });
      this.loadPending();
    }).catch(() => {});
  },

  confirm(e) {
    const { id, accept } = e.currentTarget.dataset;
    request({
      path: '/api/user/bind/confirm',
      method: 'POST',
      data: { bindingId: Number(id), accept: accept === true || accept === 'true' },
      showLoading: true
    }).then(() => {
      wx.showToast({ title: '已确认', icon: 'success' });
      wx.reLaunch({ url: '/pages/index/index' });
    }).catch(() => {
      this.loadPending();
    });
  },

  goHome() {
    wx.reLaunch({ url: '/pages/index/index' });
  }
});
