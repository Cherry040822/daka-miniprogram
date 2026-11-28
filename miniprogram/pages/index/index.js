const { request, fmtDate } = require('../../utils/request');

Page({
  data: {
    user: null,
    isChecker: false,
    partnerName: '',
    today: '',
    todayText: '',
    // 打卡者视角
    items: [],
    recordMap: {},
    doneCount: 0,
    // 监管者视角
    partnerItems: [],
    partnerRecordMap: {},
    partnerDone: 0,
    partnerDue: 0,
    loading: true
  },

  onShow() {
    const app = getApp();
    app.login().then((user) => {
      if (!user.role) {
        wx.reLaunch({ url: '/pages/login/login' });
        return;
      }
      // 监管者没绑定打卡者时无事可做，去绑定页
      if (user.role === 'SUPERVISOR' && user.bindStatus !== 'ACTIVE') {
        wx.reLaunch({ url: '/pages/bind/bind' });
        return;
      }
      const today = fmtDate(new Date());
      const now = new Date();
      const weekNames = ['日', '一', '二', '三', '四', '五', '六'];
      this.setData({
        user,
        isChecker: user.role === 'CHECKER',
        partnerName: user.partnerNickname || '对方',
        today,
        todayText: `${now.getMonth() + 1}月${now.getDate()}日 周${weekNames[now.getDay()]}`
      });
      this.load();
    }).catch(() => {});
  },

  load() {
    this.setData({ loading: true });
    const done = () => this.setData({ loading: false });
    if (this.data.isChecker) {
      Promise.all([
        request({ path: '/api/item' }),
        request({ path: '/api/check/day?date=' + this.data.today })
      ]).then(([items, records]) => {
        const recordMap = {};
        (records || []).forEach((r) => {
          recordMap[r.itemId] = r;
        });
        const list = (items || []).map((it) => ({
          ...it,
          record: recordMap[it.id] || null,
          dueToday: this.isDueToday(it)
        }));
        this.setData({
          items: list,
          recordMap,
          doneCount: (records || []).length
        });
        done();
      }).catch(done);
    } else {
      const partner = this.data.user.partnerOpenid;
      Promise.all([
        request({ path: '/api/item?target=' + partner }),
        request({ path: '/api/check/day?date=' + this.data.today + '&target=' + partner })
      ]).then(([items, records]) => {
        const recordMap = {};
        (records || []).forEach((r) => {
          recordMap[r.itemId] = r;
        });
        const list = (items || []).map((it) => ({
          ...it,
          record: recordMap[it.id] || null
        }));
        this.setData({
          partnerItems: list,
          partnerRecordMap: recordMap,
          partnerDone: (records || []).length,
          partnerDue: list.length
        });
        done();
      }).catch(done);
    }
  },

  isDueToday(item) {
    if (item.scheduleType === 'DAILY') {
      return true;
    }
    const weekday = new Date().getDay() || 7;
    return (item.weekdays || []).indexOf(weekday) >= 0;
  },

  tapItem(e) {
    const id = e.currentTarget.dataset.id;
    const item = this.data.items.find((it) => it.id === id);
    if (!item) {
      return;
    }
    if (item.record && item.record.type === 'CHECK') {
      wx.showToast({ title: '今天已经打卡了', icon: 'none' });
      return;
    }
    if (!item.dueToday) {
      wx.showModal({
        title: '今天不需要打卡',
        content: `「${item.name}」今天不在打卡计划内，要补打吗？`,
        confirmText: '仍然打卡',
        success: (res) => {
          if (res.confirm) {
            this.doCheck(id);
          }
        }
      });
      return;
    }
    this.doCheck(id);
  },

  doCheck(itemId) {
    wx.showModal({
      title: '确认打卡',
      editable: true,
      placeholderText: '写点什么（可留空）',
      success: (res) => {
        if (!res.confirm) {
          return;
        }
        request({
          path: '/api/check',
          method: 'POST',
          data: { itemId, note: res.content || '' },
          showLoading: true
        }).then(() => {
          wx.showToast({ title: '打卡成功', icon: 'success' });
          this.load();
        }).catch(() => {});
      }
    });
  },

  goMakeup() {
    wx.switchTab({ url: '/pages/calendar/calendar' });
  },

  goItems() {
    wx.navigateTo({ url: '/pages/items/items' });
  },

  goBind() {
    wx.navigateTo({ url: '/pages/bind/bind' });
  },

  onPullDownRefresh() {
    this.load();
    setTimeout(() => wx.stopPullDownRefresh(), 500);
  }
});
