const { request, fmtMonth, fmtDate } = require('../../utils/request');

const STATUS_TEXT = {
  DONE: '全部完成',
  PARTIAL: '部分完成',
  MADE_UP: '漏打已补',
  MISSED: '漏打',
  NONE: '无需打卡',
  FUTURE: ''
};

Page({
  data: {
    isChecker: false,
    partnerName: '',
    targetOpenid: '',
    month: '',
    monthText: '',
    today: '',
    weekHead: ['一', '二', '三', '四', '五', '六', '日'],
    cells: [],
    selectedDate: '',
    selectedDay: null,
    records: [],
    // 补卡：日历是 tabBar 页，不能带参跳转，所以在这里选打卡项
    items: [],
    makeupItemId: null,
    makeupItemName: '',
    makeupImageRequired: false,
    // 补卡弹层
    showMakeup: false,
    makeupDate: '',
    makeupNote: '',
    makeupImage: ''
  },

  onLoad() {
    const now = new Date();
    this.setData({
      month: fmtMonth(now),
      monthText: `${now.getFullYear()}年${now.getMonth() + 1}月`,
      today: fmtDate(now)
    });
  },

  onShow() {
    getApp().ensureUser().then((user) => {
      const isChecker = user.role === 'CHECKER';
      this.setData({
        isChecker,
        partnerName: user.partnerNickname || '对方',
        targetOpenid: isChecker ? '' : user.partnerOpenid
      });
      this.loadMonth();
      if (isChecker) {
        request({ path: '/api/item' })
          .then((items) => this.setData({ items: items || [] }))
          .catch(() => {});
      }
    }).catch(() => {});
  },

  loadMonth() {
    const target = this.data.targetOpenid ? '&target=' + this.data.targetOpenid : '';
    request({ path: '/api/check/calendar?month=' + this.data.month + target })
      .then((days) => this.buildCells(days || []))
      .catch(() => {});
  },

  buildCells(days) {
    const cells = [];
    if (days.length > 0) {
      const first = new Date(days[0].date.replace(/-/g, '/'));
      const lead = first.getDay() === 0 ? 6 : first.getDay() - 1;
      for (let i = 0; i < lead; i++) {
        cells.push({ key: 'blank' + i, blank: true });
      }
    }
    days.forEach((d) => {
      cells.push({
        key: d.date,
        date: d.date,
        day: Number(d.date.split('-')[2]),
        status: d.status,
        statusText: STATUS_TEXT[d.status] || '',
        dueCount: d.dueCount,
        checkedCount: d.checkedCount,
        missedCount: d.missedCount,
        missedMadeUpCount: d.missedMadeUpCount,
        isToday: d.date === this.data.today
      });
    });
    this.setData({ cells });
  },

  prevMonth() {
    this.shiftMonth(-1);
  },

  nextMonth() {
    this.shiftMonth(1);
  },

  shiftMonth(delta) {
    const d = new Date(this.data.month + '-01T00:00:00');
    d.setMonth(d.getMonth() + delta);
    this.setData({
      month: fmtMonth(d),
      monthText: `${d.getFullYear()}年${d.getMonth() + 1}月`,
      selectedDate: '',
      selectedDay: null,
      records: []
    });
    this.loadMonth();
  },

  tapDay(e) {
    const cell = e.currentTarget.dataset.cell;
    if (!cell || cell.blank || cell.status === 'FUTURE') {
      return;
    }
    this.setData({ selectedDate: cell.date, selectedDay: cell });
    this.loadRecords(cell.date);
  },

  loadRecords(date) {
    const target = this.data.targetOpenid ? '&target=' + this.data.targetOpenid : '';
    request({ path: '/api/check/day?date=' + date + target })
      .then((records) => this.setData({ records: records || [] }))
      .catch(() => {});
  },

  pickMakeupItem(e) {
    const id = Number(e.currentTarget.dataset.id);
    const item = this.data.items.find((it) => it.id === id);
    this.setData({
      makeupItemId: this.data.makeupItemId === id ? null : id,
      makeupItemName: item ? item.name : '',
      makeupImageRequired: !!(item && item.imageRequired)
    });
  },

  goMakeup() {
    if (!this.data.makeupItemId) {
      wx.showToast({ title: '请先选择打卡项', icon: 'none' });
      return;
    }
    const date = this.data.selectedDate;
    if (!date) {
      wx.showToast({ title: '请先在日历选择日期', icon: 'none' });
      return;
    }
    if (date >= this.data.today) {
      wx.showToast({ title: '今天或未来不支持补卡', icon: 'none' });
      return;
    }
    this.setData({ showMakeup: true, makeupDate: date, makeupNote: '', makeupImage: '' });
  },

  closeMakeup() {
    this.setData({ showMakeup: false });
  },

  onMakeupNote(e) {
    this.setData({ makeupNote: e.detail.value });
  },

  chooseMakeupImage() {
    wx.chooseMedia({
      count: 1,
      mediaType: ['image'],
      sizeType: ['compressed'],
      success: (res) => {
        const path = res.tempFiles[0].tempFilePath;
        wx.compressImage({
          src: path,
          quality: 60,
          success: (c) => {
            wx.getFileSystemManager().readFile({
              filePath: c.tempFilePath,
              encoding: 'base64',
              success: (r) => this.setData({ makeupImage: 'data:image/jpeg;base64,' + r.data }),
              fail: () => {}
            });
          }
        });
      }
    });
  },

  removeMakeupImage() {
    this.setData({ makeupImage: '' });
  },

  submitMakeup() {
    const { makeupItemId, makeupDate, makeupNote, makeupImage, makeupImageRequired } = this.data;
    if (makeupImageRequired && !makeupImage) {
      wx.showToast({ title: '该打卡项需要上传图片', icon: 'none' });
      return;
    }
    request({
      path: '/api/check/makeup',
      method: 'POST',
      data: { itemId: makeupItemId, date: makeupDate, note: makeupNote || '', image: makeupImage || null },
      showLoading: true
    }).then(() => {
      this.setData({ showMakeup: false });
      wx.showToast({ title: '补卡成功', icon: 'success' });
      this.loadMonth();
      this.loadRecords(makeupDate);
    }).catch(() => {});
  },

  stopPropagation() {}
});
