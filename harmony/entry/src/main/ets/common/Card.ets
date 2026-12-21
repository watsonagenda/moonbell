import { MoonbellSettings } from './Settings';
import { stepTitle, tr } from './Protocol';
import { bedtimeForDisplay, dateKey, formatDuration, minutesBetween, nextStep, pad2 } from './Plan';

/** Flat, string-only payload consumed by the ArkTS service card. */
export class CardFields {
  title: string = '';
  bedtime: string = '21:30';
  countdown: string = '';
  nextTitle: string = '';
  acked: boolean = false;
  streak: string = '';
  lightsOut: string = '';
  openHint: string = '';
}

export function cardFields(settings: MoonbellSettings, now: Date): CardFields {
  const fields = new CardFields();
  const bedtime = bedtimeForDisplay(now, settings);
  fields.title = tr('晚钟', 'Moonbell');
  fields.bedtime = `${pad2(settings.bedtimeHour)}:${pad2(settings.bedtimeMinute)}`;
  fields.acked = settings.ackedDate === dateKey(bedtime);
  const minutes = minutesBetween(now, bedtime);
  if (fields.acked) {
    fields.countdown = tr('已确认就寝 · 晚安', 'Confirmed bedtime · good night');
  } else if (minutes > 0) {
    fields.countdown = tr(
      `距熄灯 ${formatDuration(minutes)}`,
      `${formatDuration(minutes)} to lights-out`
    );
  } else {
    fields.countdown = tr('已到熄灯时间', 'Past lights-out');
  }
  const upcoming = nextStep(now, bedtime, settings);
  fields.nextTitle = upcoming === null ? tr('准备上床', 'Get into bed') : stepTitle(upcoming);
  fields.streak = settings.cumulativeNights > 0
    ? tr(`累计确认 ${settings.cumulativeNights} 晚`, `${settings.cumulativeNights} nights confirmed`)
    : tr('今晚早点睡', 'Wind down tonight');
  fields.lightsOut = tr('熄灯', 'LIGHTS OUT');
  fields.openHint = tr('点按打开晚钟', 'Tap to open Moonbell');
  return fields;
}
