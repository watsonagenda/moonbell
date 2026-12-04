import { common, Want } from '@kit.AbilityKit';
import { formBindingData, FormExtensionAbility, formInfo, formProvider } from '@kit.FormKit';
import { hilog } from '@kit.PerformanceAnalysisKit';
import { SettingsStore } from '../common/Settings';
import { cardFields } from '../common/Card';
import { CardStore } from '../common/CardStore';

export default class EntryFormAbility extends FormExtensionAbility {

  onAddForm(want: Want): formBindingData.FormBindingData {
    const formId = want.parameters?.[formInfo.FormParam.IDENTITY_KEY] as string;
    if (formId) {
      CardStore.remember(this.context as common.Context, formId);
    }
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

  onRemoveForm(formId: string): void {
    CardStore.forget(this.context as common.Context, formId);
  }
}
