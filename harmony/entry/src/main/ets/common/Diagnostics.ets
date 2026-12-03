import { fileIo as fs } from '@kit.CoreFileKit';
import { common } from '@kit.AbilityKit';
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
}
