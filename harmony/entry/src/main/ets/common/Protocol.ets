import { i18n } from '@kit.LocalizationKit';

export interface RitualStep {
  key: string;
  offsetMinutes: number;
  zhTitle: string;
  enTitle: string;
  zhBody: string;
  enBody: string;
}

export const RITUAL_STEPS: RitualStep[] = [
  {
    key: 'caffeine', offsetMinutes: -480,
    zhTitle: '最后一杯咖啡', enTitle: 'Last caffeine',
    zhBody: '13:00 前停止咖啡、浓茶与能量饮料。',
    enBody: 'Stop coffee, tea and energy drinks by 13:00.'
  },
  {
    key: 'alcohol', offsetMinutes: -240,
    zhTitle: '今晚的最后一杯酒', enTitle: 'Last alcoholic drink',
    zhBody: '酒精能催眠，却会把后半夜撕碎。17:00 前结束。',
    enBody: 'Alcohol fragments the second half of the night. Stop by 17:00.'
  },
  {
    key: 'dinner', offsetMinutes: -180,
    zhTitle: '晚餐收尾', enTitle: 'Finish dinner',
    zhBody: '18:00 前吃完适量的晚饭。',
    enBody: 'Finish a moderate dinner by 18:00.'
  },
  {
    key: 'exercise', offsetMinutes: -150,
    zhTitle: '高强度运动收工', enTitle: 'End hard workouts',
    zhBody: '剧烈训练在 18:30 前结束。',
    enBody: 'Finish vigorous training by 18:30.'
  },
  {
    key: 'lights', offsetMinutes: -120,
    zhTitle: '调暗灯光，屏幕转暖', enTitle: 'Dim lights, warm screens',
    zhBody: '用台灯代替顶灯，屏幕切到最暖的夜间模式。',
    enBody: 'Lamps instead of overhead lights; warmest night mode.'
  },
  {
    key: 'work', offsetMinutes: -90,
    zhTitle: '工作下线，明早再说', enTitle: 'Work offline',
    zhBody: '19:30 前合上电脑、退出工作消息。',
    enBody: 'Close the laptop and work chat by 19:30.'
  },
  {
    key: 'shower', offsetMinutes: -75,
    zhTitle: '泡个热水澡', enTitle: 'Warm shower or bath',
    zhBody: '40–42.5 °C、至少 10 分钟，睡前 1–1.5 小时结束。',
    enBody: '40–42.5 °C for at least 10 minutes, 1–1.5 h before bed.'
  },
  {
    key: 'phone', offsetMinutes: -60,
    zhTitle: '手机去客厅充电', enTitle: 'Phone to the hallway',
    zhBody: '20:00 前把手机放到卧室外充电。',
    enBody: 'Charger outside the bedroom by 20:00.'
  },
  {
    key: 'bedroom', offsetMinutes: -45,
    zhTitle: '卧室进入睡眠模式', enTitle: 'Bedroom to sleep mode',
    zhBody: '睡衣、刷牙、洗漱，然后凉爽、黑暗、安静。',
    enBody: 'Pajamas, teeth, wash — cool, dark, quiet.'
  },
  {
    key: 'brain', offsetMinutes: -30,
    zhTitle: '写下明天的事', enTitle: 'Dump tomorrow’s list',
    zhBody: '花 5 分钟写下明天的待办，然后合上本子。',
    enBody: 'Five minutes writing tomorrow’s tasks, then close it.'
  },
  {
    key: 'book', offsetMinutes: -15,
    zhTitle: '上床读纸质书', enTitle: 'In bed with a paper book',
    zhBody: '只在困了时上床；不刷信息流，不看短视频。',
    enBody: 'Only if drowsy: print book, no feeds, no short videos.'
  },
  {
    key: 'lightsout', offsetMinutes: 0,
    zhTitle: '熄灯', enTitle: 'Lights out',
    zhBody: '到睡点了。',
    enBody: 'It’s bedtime.'
  }
];

export function isChinese(): boolean {
  try {
    return i18n.System.getSystemLanguage().toLowerCase().startsWith('zh');
  } catch (error) {
    return true;
  }
}

export function tr(zh: string, en: string): string {
  return isChinese() ? zh : en;
}

export function stepTitle(step: RitualStep): string {
  return isChinese() ? step.zhTitle : step.enTitle;
}

export function stepBody(step: RitualStep): string {
  return isChinese() ? step.zhBody : step.enBody;
}
