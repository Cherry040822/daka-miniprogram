const { request, fmtDate } = require('../../utils/request');

Page({
  data: {
    isChecker: false,
    partnerName: '',
    reports: [],
    expandedId: null
  },

  onShow() {
    getApp().ensureUser().then((user) => {
      const isChecker = user.role === 'CHECKER';
      this.setData({ isChecker, partnerName: user.partnerNickname || '对方' });
      this.load();
    }).catch(() => {});
  },

  load() {
    const path = this.data.isChecker ? '/api/report/mine' : '/api/report/supervised';
    request({ path, showLoading: true })
      .then((list) => {
        const reports = (list || []).map((r) => {
          let details = [];
          try {
            details = JSON.parse(r.detailJson || '[]');
          } catch (e) {
            details = [];
          }
          const missed = (r.expectedCount || 0) - (r.checkedCount || 0);
          return {
            ...r,
            details,
            missed,
            allDone: missed === 0,
            dateShort: (r.reportDate || '').slice(5)
          };
        });
        this.setData({ reports });
      })
      .catch(() => {});
  },

  toggle(e) {
    const id = e.currentTarget.dataset.id;
    this.setData({ expandedId: this.data.expandedId === id ? null : id });
  },

  settleToday() {
    const yesterday = fmtDate(new Date(Date.now() - 86400000));
    wx.showModal({
      title: '立即结算日报',
      content: `将结算 ${yesterday} 的日报，用于补跑或测试。继续？`,
      success: (res) => {
        if (!res.confirm) {
          return;
        }
        request({
          path: '/api/report/settle?date=' + yesterday,
          method: 'POST',
          showLoading: true
        }).then((msg) => {
          wx.showToast({ title: msg || '已结算', icon: 'success' });
          this.load();
        }).catch(() => {});
      }
    });
  }
});
