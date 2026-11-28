const { request, fmtDate } = require('../../utils/request');

const RANGES = [
  { key: '7', label: '近7天', days: 7 },
  { key: '30', label: '近30天', days: 30 },
  { key: '90', label: '近90天', days: 90 }
];

Page({
  data: {
    ranges: RANGES,
    activeRange: '30',
    isChecker: false,
    partnerName: '',
    targetOpenid: '',
    stats: null
  },

  onShow() {
    getApp().ensureUser().then((user) => {
      const isChecker = user.role === 'CHECKER';
      this.setData({
        isChecker,
        partnerName: user.partnerNickname || '对方',
        targetOpenid: isChecker ? '' : user.partnerOpenid
      });
      this.load();
    }).catch(() => {});
  },

  switchRange(e) {
    this.setData({ activeRange: e.currentTarget.dataset.key });
    this.load();
  },

  load() {
    const range = RANGES.find((r) => r.key === this.data.activeRange) || RANGES[1];
    const end = fmtDate(new Date());
    const start = fmtDate(new Date(Date.now() - (range.days - 1) * 86400000));
    const target = this.data.targetOpenid ? '&target=' + this.data.targetOpenid : '';
    request({ path: `/api/stats?start=${start}&end=${end}${target}`, showLoading: true })
      .then((stats) => {
        const items = (stats.items || []).map((it) => ({
          ...it,
          rate: it.expectedDays === 0 ? 0 : Math.round((it.checkedDays / it.expectedDays) * 100)
        }));
        this.setData({ stats: { ...stats, items } });
      })
      .catch(() => {});
  }
});
