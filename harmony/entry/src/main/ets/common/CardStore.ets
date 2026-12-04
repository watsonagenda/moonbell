import { common } from '@kit.AbilityKit';
import { preferences } from '@kit.ArkData';
import { formBindingData, formProvider } from '@kit.FormKit';
import { cardFields } from './Card';
import { SettingsStore } from './Settings';

const STORE_NAME = 'moonbell_forms';
const IDS_KEY = 'ids';

/**
 * Tracks the live service-card form ids so the app can refresh them as soon as
 * the user saves settings, borrows time or confirms bed. Without this the card
 * would wait for the system's 30-minute form update.
 */
export class CardStore {

  private static async store(context: common.Context): Promise<preferences.Preferences> {
    return await preferences.getPreferences(context, STORE_NAME);
  }

  static async remember(context: common.Context, formId: string): Promise<void> {
    if (formId.length === 0) {
      return;
    }
    try {
      const store = await CardStore.store(context);
      const raw = await store.get(IDS_KEY, '') as string;
      const ids = raw.length > 0 ? raw.split(',') : [];
      if (ids.indexOf(formId) < 0) {
        ids.push(formId);
        await store.put(IDS_KEY, ids.join(','));
        await store.flush();
      }
    } catch (error) {
      // The card is optional; failing to remember it must never break the form.
    }
  }

  static async forget(context: common.Context, formId: string): Promise<void> {
    try {
      const store = await CardStore.store(context);
      const raw = await store.get(IDS_KEY, '') as string;
      if (raw.length === 0) {
        return;
      }
      const kept: string[] = [];
      const ids = raw.split(',');
      for (let index = 0; index < ids.length; index++) {
        if (ids[index].length > 0 && ids[index] !== formId) {
          kept.push(ids[index]);
        }
      }
      await store.put(IDS_KEY, kept.join(','));
      await store.flush();
    } catch (error) {
      // Ignore: a stale id is cleaned up on the next refresh.
    }
  }

  /** Push the current settings to every card the user has added. */
  static async refresh(context: common.Context): Promise<void> {
    try {
      const store = await CardStore.store(context);
      const raw = await store.get(IDS_KEY, '') as string;
      if (raw.length === 0) {
        return;
      }
      const ids = raw.split(',');
      const data = formBindingData.createFormBindingData(
        cardFields(SettingsStore.current, new Date())
      );
      const alive: string[] = [];
      for (let index = 0; index < ids.length; index++) {
        const id = ids[index];
        if (id.length === 0) {
          continue;
        }
        try {
          await formProvider.updateForm(id, data);
          alive.push(id);
        } catch (error) {
          // The card was removed while the app was closed; drop the id.
        }
      }
      if (alive.length !== ids.length) {
        await store.put(IDS_KEY, alive.join(','));
        await store.flush();
      }
    } catch (error) {
      // Cards are an ambient extra; never surface this failure in the UI.
    }
  }
}
