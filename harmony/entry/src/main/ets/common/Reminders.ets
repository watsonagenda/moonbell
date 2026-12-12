import { reminderAgentManager } from '@kit.BackgroundTasksKit';
import { notificationManager } from '@kit.NotificationKit';
import { common } from '@kit.AbilityKit';
import { BusinessError } from '@kit.BasicServicesKit';
import { SettingsStore } from './Settings';
import { RITUAL_STEPS, stepBody, stepTitle, tr } from './Protocol';
import { bedtimeHourMinute, dateKey, isStepEnabled, nextBedtime, pad2, stepOffset } from './Plan';
import { Diagnostics } from './Diagnostics';

export class Reminders {
  static async requestPermission(context: common.UIAbilityContext): Promise<boolean> {
    try {
      if (!await notificationManager.isNotificationEnabled()) {
        await notificationManager.requestEnableNotification(context);
      }
      return await notificationManager.isNotificationEnabled();
    } catch (error) {
      return false;
    }
  }

  private static wantAgent(): reminderAgentManager.WantAgent {
    return {
      pkgName: 'io.github.watsonagenda.moonbell',
      abilityName: 'EntryAbility'
    };
  }

  static async publishAll(context: common.UIAbilityContext, skipTonight: boolean): Promise<boolean> {
    try {
      const settings = SettingsStore.current;
      // Clear the published marker on disk before cancelling: if the process
      // dies mid-republish, the next launch must see an unfinished publish and
      // repair it instead of trusting a stale "published today".
      settings.lastPublishDate = '';
      await SettingsStore.save(context);
      await reminderAgentManager.cancelAllReminders();

      let stepCount = 0;
      for (let index = 0; index < RITUAL_STEPS.length; index++) {
        const step = RITUAL_STEPS[index];
        if (!isStepEnabled(settings, step.key)) {
          continue;
        }
        const offset = stepOffset(settings, step);
        const hm = bedtimeHourMinute(settings, offset);
        const alarm: reminderAgentManager.ReminderRequestAlarm = {
          reminderType: reminderAgentManager.ReminderType.REMINDER_TYPE_ALARM,
          hour: hm[0],
          minute: hm[1],
          daysOfWeek: [1, 2, 3, 4, 5, 6, 7],
          title: `${pad2(hm[0])}:${pad2(hm[1])} · ${stepTitle(step)}`,
          content: stepBody(step),
          notificationId: 100 + index,
          slotType: notificationManager.SlotType.SERVICE_INFORMATION,
          ringDuration: 2,
          wantAgent: Reminders.wantAgent()
        };
        await reminderAgentManager.publishReminder(alarm);
        stepCount += 1;
      }

      const now = new Date();
      const first = nextBedtime(now, settings);
      if (skipTonight) {
        first.setDate(first.getDate() + 1);
      }
      for (let offset = 0; offset < 7; offset++) {
        const date = new Date(first.getTime());
        date.setDate(first.getDate() + offset);
        const dateTime: reminderAgentManager.LocalDateTime = {
          year: date.getFullYear(),
          month: date.getMonth() + 1,
          day: date.getDate(),
          hour: settings.bedtimeHour,
          minute: settings.bedtimeMinute,
          second: 0
        };
        const bedtimeReminder: reminderAgentManager.ReminderRequestCalendar = {
          reminderType: reminderAgentManager.ReminderType.REMINDER_TYPE_CALENDAR,
          dateTime: dateTime,
          title: tr('熄灯时间到', 'Lights out'),
          content: tr('该睡了。手机放下，上床。', 'Time to sleep. Phone down, get in bed.'),
          ringDuration: 1800,
          snoozeTimes: 3,
          timeInterval: 300,
          ringChannel: reminderAgentManager.RingChannel.RING_CHANNEL_ALARM,
          actionButton: [
            {
              title: tr('贪睡 5 分钟', 'Snooze 5 min'),
              type: reminderAgentManager.ActionButtonType.ACTION_BUTTON_TYPE_SNOOZE
            },
            {
              title: tr('关闭', 'Close'),
              type: reminderAgentManager.ActionButtonType.ACTION_BUTTON_TYPE_CLOSE
            }
          ],
          notificationId: 200 + offset,
          slotType: notificationManager.SlotType.SERVICE_INFORMATION,
          wantAgent: Reminders.wantAgent()
        };
        await reminderAgentManager.publishReminder(bedtimeReminder);
      }

      const morning: reminderAgentManager.ReminderRequestAlarm = {
        reminderType: reminderAgentManager.ReminderType.REMINDER_TYPE_ALARM,
        hour: settings.wakeHour,
        minute: settings.wakeMinute,
        daysOfWeek: [1, 2, 3, 4, 5, 6, 7],
        title: tr('早上好', 'Good morning'),
        content: tr('拉开窗帘，让晨光进来。', 'Open the curtains — catch the morning light.'),
        notificationId: 300,
        slotType: notificationManager.SlotType.SERVICE_INFORMATION,
        ringDuration: 2,
        wantAgent: Reminders.wantAgent()
      };
      await reminderAgentManager.publishReminder(morning);

      if (settings.whiteSpaceEnabled) {
        const whiteSpace: reminderAgentManager.ReminderRequestAlarm = {
          reminderType: reminderAgentManager.ReminderType.REMINDER_TYPE_ALARM,
          hour: settings.whiteSpaceHour,
          minute: settings.whiteSpaceMinute,
          daysOfWeek: [1, 2, 3, 4, 5, 6, 7],
          title: tr('这 20 分钟是你的', 'These 20 minutes are yours'),
          content: tr(
            '不是生产时间，也不是从什么事里休息。就是属于你的时间。',
            'Not productive time. Not a break from something. Just time that belongs to you.'
          ),
          notificationId: 400,
          slotType: notificationManager.SlotType.SERVICE_INFORMATION,
          ringDuration: 2,
          wantAgent: Reminders.wantAgent()
        };
        await reminderAgentManager.publishReminder(whiteSpace);
      }

      settings.lastPublishDate = dateKey(new Date());
      await SettingsStore.save(context);
      Diagnostics.log(
        context,
        'Reminders',
        `published steps=${stepCount} bedtime=7 morning=1 whiteSpace=${settings.whiteSpaceEnabled ? 1 : 0}`
      );
      return true;
    } catch (error) {
      const failure = error as BusinessError;
      Diagnostics.log(context, 'Reminders', `publish failed ${failure.code} ${failure.message}`);
      return false;
    }
  }
}
