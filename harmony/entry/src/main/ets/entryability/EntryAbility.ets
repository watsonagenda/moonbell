import { AbilityConstant, UIAbility, Want } from '@kit.AbilityKit';
import { window } from '@kit.ArkUI';
import { hilog } from '@kit.PerformanceAnalysisKit';
import { SettingsStore } from '../common/Settings';

export default class EntryAbility extends UIAbility {
  onCreate(_want: Want, _launchParam: AbilityConstant.LaunchParam): void {
    SettingsStore.load(this.context).catch((): void => {
      hilog.error(0x0000, 'Moonbell', 'settings load failed');
    });
  }

  onWindowStageCreate(windowStage: window.WindowStage): void {
    windowStage.loadContent('pages/Index').catch((): void => {
      hilog.error(0x0000, 'Moonbell', 'failed to load Index');
    });
  }
}
