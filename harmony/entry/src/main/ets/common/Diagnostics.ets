import { fileIo as fs } from '@kit.CoreFileKit';
import { common } from '@kit.AbilityKit';
import { systemShare } from '@kit.ShareKit';
import { uniformTypeDescriptor as utd } from '@kit.ArkData';
import { SettingsStore } from './Settings';

export class Diagnostics {
  static log(context: common.UIAbilityContext, tag: string, message: string): void {
    if (!SettingsStore.current.diagnostics) {
      return;
    }
    const path = Diagnostics.path(context);
    try {
      const file = fs.openSync(path, fs.OpenMode.READ_WRITE | fs.OpenMode.CREATE | fs.OpenMode.APPEND);
      fs.writeSync(file.fd, `${new Date().toISOString()} ${tag}: ${message}\n`);
      fs.closeSync(file);
    } catch (error) {
      // Diagnostics must never break the app.
    }
  }

  static path(context: common.UIAbilityContext): string {
    return `${context.filesDir}/moonbell-harmony.log`;
  }

  static read(context: common.UIAbilityContext): string {
    try {
      return fs.readTextSync(Diagnostics.path(context));
    } catch (error) {
      return '';
    }
  }

  /** Opens the system share sheet with the local log text; returns false when there is nothing to share. */
  static async share(context: common.UIAbilityContext): Promise<boolean> {
    const text = Diagnostics.read(context);
    if (text.length === 0) {
      return false;
    }
    try {
      const data = new systemShare.SharedData({
        utd: utd.UniformDataType.PLAIN_TEXT,
        title: 'Moonbell 诊断日志 / diagnostics',
        content: text
      });
      const controller = new systemShare.ShareController(data);
      await controller.show(context, {
        previewMode: systemShare.SharePreviewMode.DEFAULT,
        selectionMode: systemShare.SelectionMode.SINGLE
      });
      return true;
    } catch (error) {
      return false;
    }
  }

  static clear(context: common.UIAbilityContext): void {
    try {
      fs.unlinkSync(Diagnostics.path(context));
    } catch (error) {
      // Already empty or inaccessible; nothing to do.
    }
  }
}
