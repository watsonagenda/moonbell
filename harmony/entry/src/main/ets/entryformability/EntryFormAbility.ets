import { common, Want } from '@kit.AbilityKit';
import { formBindingData, FormExtensionAbility, formProvider } from '@kit.FormKit';
import { hilog } from '@kit.PerformanceAnalysisKit';
import { SettingsStore } from '../common/Settings';
import { cardFields } from '../common/Card';

export default class EntryFormAbility extends FormExtensionAbility {

  onAddForm(_want: Want): formBindingData.FormBindingData {
    const settings = SettingsStore.peek(this.context as common.Context);
    return formBindingData.createFormBindingData(cardFields(settings, new Date()));
  }

  onUpdateForm(formId: string): void {
    const settings = SettingsStore.peek(this.context as common.Context);
    const data = formBindingData.createFormBindingData(cardFields(settings, new Date()));
    formProvider.updateForm(formId, data).catch((error: Error): void => {
      hilog.warn(0x0000, 'Moonbell', `form update failed: ${error.message}`);
    });
  }
}
