import { Want } from '@kit.AbilityKit';
import { BusinessError } from '@kit.BasicServicesKit';
import { formBindingData, FormExtensionAbility, formInfo, formProvider } from '@kit.FormKit';
import { hilog } from '@kit.PerformanceAnalysisKit';
import { LoopLogStore } from '../data/LoopLogStore';
import {
  HabitItemModel,
  LoopLogSnapshot,
  MedItemInput,
  MedSlotModel,
  WaterCardModel
} from '../model/LoopLogModels';
import { sceneTagLabel } from '../theme/WarmSoftTheme';

const TAG: string = 'LoopLogEntryFormAbility';
const DOMAIN: number = 0xD001;

interface FormEventPayload {
  action?: string;
  ml?: number;
  slotId?: string;
  habitId?: string;
  dateIso?: string;
}

interface MedCardSlotBinding {
  slotId: string;
  planTime: string;
  sceneLabel: string;
  summary: string;
  done: boolean;
  isDue: boolean;
  actionLabel: string;
}

interface TodayCardRowBinding {
  rowId: string;
  title: string;
  subtitle: string;
  actionText: string;
  accentRole: string;
  done: boolean;
  isDue: boolean;
  actionType: string;
  waterMl: number;
  targetId: string;
}

export default class EntryFormAbility extends FormExtensionAbility {
  onAddForm(want: Want): formBindingData.FormBindingData {
    const params: Record<string, Object> | undefined = want.parameters as Record<string, Object> | undefined;
    const rawId: Object | undefined = params !== undefined ? params[formInfo.FormParam.IDENTITY_KEY] : undefined;
    const formId: string = typeof rawId === 'string' ? rawId : '';

    const store: LoopLogStore = LoopLogStore.getInstance();
    const initialData: Record<string, Object> = this.buildFormData(store.getSnapshot());
    const binding: formBindingData.FormBindingData = formBindingData.createFormBindingData(initialData);

    if (formId.length > 0) {
      void this.refreshFormFromStore(formId);
    }
    return binding;
  }

  onCastToNormalForm(formId: string): void {
    hilog.info(DOMAIN, TAG, `onCastToNormalForm: ${formId}`);
  }

  onUpdateForm(formId: string): void {
    void this.refreshFormFromStore(formId);
  }

  onFormEvent(formId: string, message: string): void {
    void this.handleFormEvent(formId, message);
  }

  onRemoveForm(formId: string): void {
    hilog.info(DOMAIN, TAG, `onRemoveForm: ${formId}`);
  }

  private async refreshFormFromStore(formId: string): Promise<void> {
    try {
      const store: LoopLogStore = LoopLogStore.getInstance();
      await store.init(this.context);
      const snapshot: LoopLogSnapshot = store.getSnapshot();
      const binding: formBindingData.FormBindingData = formBindingData.createFormBindingData(
        this.buildFormData(snapshot)
      );
      await formProvider.updateForm(formId, binding);
    } catch (err) {
      const bizErr: BusinessError = err as BusinessError;
      hilog.error(DOMAIN, TAG, `refreshFormFromStore failed: ${bizErr.code} ${bizErr.message}`);
    }
  }

  private async handleFormEvent(formId: string, message: string): Promise<void> {
    try {
      const store: LoopLogStore = LoopLogStore.getInstance();
      await store.init(this.context);
      const snapshotBefore: LoopLogSnapshot = store.getSnapshot();

      const payload: FormEventPayload = JSON.parse(message) as FormEventPayload;
      const action: string = typeof payload.action === 'string' ? payload.action : '';

      if (action === 'ADD_WATER') {
        const ml: number = typeof payload.ml === 'number' && payload.ml > 0 ? payload.ml : 200;
        await store.addWater(ml);
      } else if (action === 'TOGGLE_MED') {
        const slotId: string = typeof payload.slotId === 'string' ? payload.slotId : '';
        if (slotId.length > 0) {
          await store.toggleMedSlot(slotId);
        }
      } else if (action === 'TOGGLE_HABIT') {
        const habitId: string = typeof payload.habitId === 'string' ? payload.habitId : '';
        const dateIso: string = typeof payload.dateIso === 'string' && payload.dateIso.length > 0
          ? payload.dateIso
          : snapshotBefore.todayIso;
        if (habitId.length > 0) {
          await store.toggleHabitDate(habitId, dateIso);
        }
      }

      const updatedSnapshot: LoopLogSnapshot = store.getSnapshot();
      const binding: formBindingData.FormBindingData = formBindingData.createFormBindingData(
        this.buildFormData(updatedSnapshot)
      );
      await formProvider.updateForm(formId, binding);
    } catch (err) {
      const bizErr: BusinessError = err as BusinessError;
      hilog.error(DOMAIN, TAG, `handleFormEvent failed: ${bizErr.code} ${bizErr.message}`);
    }
  }

  private pad2(n: number): string {
    return n < 10 ? `0${n}` : `${n}`;
  }

  private formatSlotTime(slot: MedSlotModel): string {
    return `${this.pad2(slot.hour)}:${this.pad2(slot.minute)}`;
  }

  private formatMedItemsSummary(items: MedItemInput[]): string {
    if (items.length === 0) {
      return '按计划服药';
    }
    const parts: string[] = [];
    for (let i: number = 0; i < items.length; i++) {
      const item: MedItemInput = items[i];
      const name: string = item.name.trim();
      const amt: string = item.amount.trim();
      if (name.length > 0 && amt.length > 0) {
        parts.push(`${name} × ${amt}`);
      } else if (name.length > 0) {
        parts.push(name);
      }
    }
    return parts.length > 0 ? parts.join(' + ') : '按计划服药';
  }

  private extractDayNumber(todayIso: string): string {
    const parts: string[] = todayIso.split('-');
    if (parts.length === 3) {
      const d: number = parseInt(parts[2], 10);
      if (Number.isFinite(d)) {
        return String(d);
      }
    }
    return String(new Date().getDate());
  }

  private formatMonthWeekday(todayIso: string): string {
    const weekdays: string[] = ['周日', '周一', '周二', '周三', '周四', '周五', '周六'];
    const parts: string[] = todayIso.split('-');
    if (parts.length === 3) {
      const y: number = parseInt(parts[0], 10);
      const m: number = parseInt(parts[1], 10);
      const d: number = parseInt(parts[2], 10);
      if (Number.isFinite(y) && Number.isFinite(m) && Number.isFinite(d)) {
        const dt: Date = new Date(y, m - 1, d);
        return `${m}月 · ${weekdays[dt.getDay()]}`;
      }
    }
    const now: Date = new Date();
    return `${now.getMonth() + 1}月 · ${weekdays[now.getDay()]}`;
  }

  private buildWaterFields(water: WaterCardModel | undefined, target: Record<string, Object>): void {
    const currentMl: number = water !== undefined ? water.todayMl : 0;
    const targetMl: number = water !== undefined && water.targetMl > 0 ? water.targetMl : 2000;
    const pct: number = Math.min(100, Math.max(0, Math.round((currentMl / targetMl) * 100)));
    const goalReached: boolean = water !== undefined && targetMl > 0 && currentMl >= targetMl;

    let step1: number = 200;
    let step2: number = 300;
    if (water !== undefined) {
      const validSteps: number[] = [];
      for (let i: number = 0; i < water.steps.length; i++) {
        if (water.steps[i] > 0) {
          validSteps.push(water.steps[i]);
        }
      }
      if (validSteps.length >= 2) {
        step1 = validSteps[0];
        step2 = validSteps[1];
      } else if (validSteps.length === 1) {
        step1 = validSteps[0];
      }
    }

    target['waterCurrent'] = currentMl;
    target['waterTarget'] = targetMl;
    target['waterPercent'] = pct;
    target['waterStep1'] = step1;
    target['waterStep2'] = step2;
    target['waterGoalReached'] = goalReached;
  }

  private buildMedFields(snapshot: LoopLogSnapshot, target: Record<string, Object>): void {
    const slots: MedSlotModel[] = snapshot.medCard !== undefined ? snapshot.medCard.slots : [];
    let doneCount: number = 0;
    for (let i: number = 0; i < slots.length; i++) {
      if (slots[i].done) {
        doneCount++;
      }
    }
    const totalCount: number = slots.length;
    const allDone: boolean = totalCount > 0 && doneCount === totalCount;
    const badgeText: string = allDone ? '✓ 全部已服' : `${doneCount} / ${totalCount}`;

    let orderedSlots: MedSlotModel[] = slots.slice();
    if (orderedSlots.length > 3) {
      const pending: MedSlotModel[] = [];
      const doneList: MedSlotModel[] = [];
      for (let i: number = 0; i < orderedSlots.length; i++) {
        if (orderedSlots[i].done) {
          doneList.push(orderedSlots[i]);
        } else {
          pending.push(orderedSlots[i]);
        }
      }
      orderedSlots = pending.concat(doneList).slice(0, 3);
    }

    const slotBindings: MedCardSlotBinding[] = [];
    for (let i: number = 0; i < orderedSlots.length; i++) {
      const s: MedSlotModel = orderedSlots[i];
      const actionLabel: string = s.done
        ? (s.actualTime !== undefined && s.actualTime.length > 0 ? `✓ ${s.actualTime}` : '✓ 已服')
        : '服药';
      slotBindings.push({
        slotId: s.id,
        planTime: this.formatSlotTime(s),
        sceneLabel: sceneTagLabel(s.sceneTag),
        summary: this.formatMedItemsSummary(s.items),
        done: s.done,
        isDue: s.isDue,
        actionLabel: actionLabel
      });
    }

    target['medDoneCount'] = doneCount;
    target['medTotalCount'] = totalCount;
    target['medBadgeText'] = badgeText;
    target['medAllDone'] = allDone;
    target['medSlots'] = slotBindings;
  }

  private buildTodayFields(snapshot: LoopLogSnapshot, target: Record<string, Object>): void {
    const todayIso: string = snapshot.todayIso;
    const rows: TodayCardRowBinding[] = [];

    let totalDaily: number = 0;
    let doneDaily: number = 0;

    // 1. Water row
    if (snapshot.waterCard !== undefined) {
      const w: WaterCardModel = snapshot.waterCard;
      totalDaily += 1;
      const waterDone: boolean = w.targetMl > 0 && w.todayMl >= w.targetMl;
      if (waterDone) {
        doneDaily += 1;
      }
      let step: number = 200;
      for (let i: number = 0; i < w.steps.length; i++) {
        if (w.steps[i] > 0) {
          step = w.steps[i];
          break;
        }
      }
      rows.push({
        rowId: 'today_water',
        title: '每日喝水',
        subtitle: `${w.todayMl}/${w.targetMl}ml`,
        actionText: `+${step}ml`,
        accentRole: 'water',
        done: waterDone,
        isDue: false,
        actionType: 'ADD_WATER',
        waterMl: step,
        targetId: w.habitId
      });
    }

    // 2. Next medication slot
    const medSlots: MedSlotModel[] = snapshot.medCard !== undefined ? snapshot.medCard.slots : [];
    totalDaily += medSlots.length;
    for (let i: number = 0; i < medSlots.length; i++) {
      if (medSlots[i].done) {
        doneDaily += 1;
      }
    }

    let pickedSlot: MedSlotModel | undefined = undefined;
    for (let i: number = 0; i < medSlots.length; i++) {
      if (!medSlots[i].done && medSlots[i].isDue) {
        pickedSlot = medSlots[i];
        break;
      }
    }
    if (pickedSlot === undefined) {
      for (let i: number = 0; i < medSlots.length; i++) {
        if (!medSlots[i].done) {
          pickedSlot = medSlots[i];
          break;
        }
      }
    }
    if (pickedSlot === undefined && medSlots.length > 0) {
      pickedSlot = medSlots[0];
    }

    if (pickedSlot !== undefined) {
      rows.push({
        rowId: `today_med_${pickedSlot.id}`,
        title: `${this.formatSlotTime(pickedSlot)} · ${this.formatMedItemsSummary(pickedSlot.items)}`,
        subtitle: sceneTagLabel(pickedSlot.sceneTag),
        actionText: pickedSlot.done ? '✓' : '服药',
        accentRole: pickedSlot.isDue && !pickedSlot.done ? 'med_due' : 'med',
        done: pickedSlot.done,
        isDue: pickedSlot.isDue,
        actionType: 'TOGGLE_MED',
        waterMl: 0,
        targetId: pickedSlot.id
      });
    }

    // 3. Regular habits (excluding HYDRATION / MEDICATION already represented above)
    const generalHabits: HabitItemModel[] = [];
    for (let i: number = 0; i < snapshot.habits.length; i++) {
      const h: HabitItemModel = snapshot.habits[i];
      if (h.presetType !== 'HYDRATION' && h.presetType !== 'MEDICATION') {
        generalHabits.push(h);
      }
    }

    totalDaily += generalHabits.length;
    const pendingHabits: HabitItemModel[] = [];
    const doneHabits: HabitItemModel[] = [];
    for (let i: number = 0; i < generalHabits.length; i++) {
      const h: HabitItemModel = generalHabits[i];
      const isDone: boolean = h.completedDates.indexOf(todayIso) !== -1;
      if (isDone) {
        doneDaily += 1;
        doneHabits.push(h);
      } else {
        pendingHabits.push(h);
      }
    }

    const orderedHabits: HabitItemModel[] = pendingHabits.concat(doneHabits);
    for (let i: number = 0; i < orderedHabits.length && rows.length < 3; i++) {
      const h: HabitItemModel = orderedHabits[i];
      const isDone: boolean = h.completedDates.indexOf(todayIso) !== -1;
      rows.push({
        rowId: `today_habit_${h.id}`,
        title: h.name,
        subtitle: h.reminderCopy.length > 0 ? h.reminderCopy : '每日打卡',
        actionText: isDone ? '✓' : '打卡',
        accentRole: 'habit',
        done: isDone,
        isDue: false,
        actionType: 'TOGGLE_HABIT',
        waterMl: 0,
        targetId: h.id
      });
    }

    const allDone: boolean = totalDaily > 0 && doneDaily === totalDaily;
    const badgeText: string = allDone ? '✓ 今日全达成' : `${doneDaily} / ${totalDaily}`;

    target['todayDayNum'] = this.extractDayNumber(todayIso);
    target['todayDateLabel'] = this.formatMonthWeekday(todayIso);
    target['todayBadgeText'] = badgeText;
    target['todayAllDone'] = allDone;
    target['todayIso'] = todayIso;
    target['todayRows'] = rows;
  }

  private buildFormData(snapshot: LoopLogSnapshot): Record<string, Object> {
    const data: Record<string, Object> = {};
    this.buildWaterFields(snapshot.waterCard, data);
    this.buildMedFields(snapshot, data);
    this.buildTodayFields(snapshot, data);
    return data;
  }
}
