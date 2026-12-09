interface MedCardSlot {
  slotId: string;
  planTime: string;
  sceneLabel: string;
  summary: string;
  done: boolean;
  isDue: boolean;
  actionLabel: string;
}

const DEFAULT_MED_SLOTS: MedCardSlot[] = [
  {
    slotId: 'med_0730',
    planTime: '07:30',
    sceneLabel: '饭前',
    summary: '护胃药 2粒',
    done: true,
    isDue: false,
    actionLabel: '✓ 07:34'
  },
  {
    slotId: 'med_1230',
    planTime: '12:30',
    sceneLabel: '饭后',
    summary: '维D3 2粒',
    done: false,
    isDue: true,
    actionLabel: '服药'
  },
  {
    slotId: 'med_1900',
    planTime: '19:00',
    sceneLabel: '饭后',
    summary: '鱼油 2粒',
    done: false,
    isDue: false,
    actionLabel: '服药'
  }
];

const medCardStorage: LocalStorage = new LocalStorage({
  'medDoneCount': 1,
  'medTotalCount': 3,
  'medBadgeText': '1 / 3',
  'medAllDone': false,
  'medSlots': DEFAULT_MED_SLOTS
} as Record<string, Object>);

@Entry(medCardStorage)
@Component
struct MedCard {
  @LocalStorageProp('medDoneCount') medDoneCount: number = 1;
  @LocalStorageProp('medTotalCount') medTotalCount: number = 3;
  @LocalStorageProp('medBadgeText') medBadgeText: string = '1 / 3';
  @LocalStorageProp('medAllDone') medAllDone: boolean = false;
  @LocalStorageProp('medSlots') medSlots: MedCardSlot[] = DEFAULT_MED_SLOTS;

  private openApp(): void {
    postCardAction(this, {
      action: 'router',
      abilityName: 'EntryAbility',
      params: {
        targetTab: 'habits'
      }
    });
  }

  private toggleMed(slotId: string): void {
    postCardAction(this, {
      action: 'message',
      params: {
        action: 'TOGGLE_MED',
        slotId: slotId
      }
    });
  }

  private rowBackground(slot: MedCardSlot): string {
    if (slot.done) {
      return '#F0F8F5';
    }
    if (slot.isDue) {
      return '#FFF3EE';
    }
    return '#FFFFFF';
  }

  private rowBorder(slot: MedCardSlot): string {
    if (slot.done) {
      return '#D6EAE2';
    }
    if (slot.isDue) {
      return '#F7D8CB';
    }
    return '#EEE7DC';
  }

  private actionBg(slot: MedCardSlot): string {
    if (slot.done) {
      return '#E5F2EE';
    }
    if (slot.isDue) {
      return '#E8835C';
    }
    return '#F5EFE7';
  }

  private actionColor(slot: MedCardSlot): string {
    if (slot.done) {
      return '#5B9A8B';
    }
    if (slot.isDue) {
      return '#FFFFFF';
    }
    return '#2F2925';
  }

  build() {
    Column() {
      // Header: Squircle Pill Icon + Title + Counter Pill
      Row() {
        Stack({ alignContent: Alignment.Center }) {
          Row()
            .width(26)
            .height(26)
            .backgroundColor('#F9F0DD')
            .borderRadius(8)
            .border({ width: 1, color: '#ECD8B8' })

          // Minimal two-tone capsule pill icon
          Row() {
            Row()
              .width(7)
              .height(7)
              .backgroundColor('#D99B4E')
              .borderRadius({ topLeft: 4, bottomLeft: 4 })
            Row()
              .width(7)
              .height(7)
              .backgroundColor('#F4C987')
              .borderRadius({ topRight: 4, bottomRight: 4 })
          }
          .rotate({ angle: -35 })
        }
        .width(26)
        .height(26)

        Text('定时用药')
          .fontSize(14)
          .fontWeight(FontWeight.Bold)
          .fontColor('#2F2925')
          .maxLines(1)
          .layoutWeight(1)
          .margin({ left: 8 })

        Text(this.medBadgeText)
          .fontSize(11)
          .fontWeight(FontWeight.Bold)
          .fontColor(this.medAllDone ? '#5B9A8B' : '#A86E24')
          .padding({ left: 9, right: 9, top: 3, bottom: 3 })
          .backgroundColor(this.medAllDone ? '#E5F2EE' : '#F9F0DD')
          .borderRadius(999)
          .maxLines(1)
      }
      .width('100%')
      .alignItems(VerticalAlign.Center)
      .onClick(() => {
        this.openApp();
      })

      if (this.medSlots.length === 0) {
        Column() {
          Text('点击前往 LoopLog 添加用药时段')
            .fontSize(12)
            .fontColor('#A69B92')
        }
        .width('100%')
        .layoutWeight(1)
        .margin({ top: 8 })
        .backgroundColor('#FAF6F0')
        .borderRadius(14)
        .border({ width: 1, color: '#EEE7DC' })
        .justifyContent(FlexAlign.Center)
        .alignItems(HorizontalAlign.Center)
        .onClick(() => {
          this.openApp();
        })
      } else {
        // Top-aligned floating slot cards
        Column({ space: 5 }) {
          ForEach(this.medSlots.slice(0, 3), (slot: MedCardSlot) => {
            Row() {
              Text(slot.planTime)
                .fontSize(11)
                .fontWeight(FontWeight.Bold)
                .fontColor('#A86E24')
                .padding({ left: 6, right: 6, top: 2, bottom: 2 })
                .backgroundColor('#FBF1E1')
                .borderRadius(6)
                .maxLines(1)

              Text(slot.sceneLabel)
                .fontSize(10)
                .fontColor('#7A7068')
                .padding({ left: 5, right: 5, top: 2, bottom: 2 })
                .backgroundColor('#F4EEE6')
                .borderRadius(6)
                .margin({ left: 5 })
                .maxLines(1)

              Text(slot.summary)
                .fontSize(12)
                .fontWeight(FontWeight.Bold)
                .fontColor('#2F2925')
                .maxLines(1)
                .textOverflow({ overflow: TextOverflow.Ellipsis })
                .layoutWeight(1)
                .margin({ left: 7, right: 6 })

              Button(slot.actionLabel)
                .height(24)
                .constraintSize({ minWidth: 48 })
                .fontSize(11)
                .fontWeight(FontWeight.Bold)
                .fontColor(this.actionColor(slot))
                .backgroundColor(this.actionBg(slot))
                .borderRadius(999)
                .padding({ left: 10, right: 10 })
                .onClick(() => {
                  this.toggleMed(slot.slotId);
                })
            }
            .width('100%')
            .height(34)
            .padding({ left: 9, right: 9 })
            .backgroundColor(this.rowBackground(slot))
            .borderRadius(13)
            .border({ width: 1, color: this.rowBorder(slot) })
            .alignItems(VerticalAlign.Center)
            .onClick(() => {
              this.toggleMed(slot.slotId);
            })
          }, (slot: MedCardSlot) => `${slot.slotId}_${slot.done}_${slot.isDue}_${slot.actionLabel}`)
        }
        .width('100%')
        .layoutWeight(1)
        .margin({ top: 7 })
        .justifyContent(FlexAlign.Start)

        if (this.medSlots.length <= 2) {
          Row() {
            Text('点击卡片管理全部用药时段 ›')
              .fontSize(11)
              .fontColor('#A69B92')
              .maxLines(1)
          }
          .width('100%')
          .height(24)
          .margin({ top: 6 })
          .backgroundColor('#99FFFFFF')
          .borderRadius(10)
          .border({ width: 1, color: '#EAE3D8' })
          .justifyContent(FlexAlign.Center)
          .alignItems(VerticalAlign.Center)
          .onClick(() => {
            this.openApp();
          })
        }
      }
    }
    .width('100%')
    .height('100%')
    .padding({ left: 13, right: 13, top: 11, bottom: 11 })
    .borderRadius(24)
    .border({ width: 1, color: '#F0E2CC' })
    .linearGradient({
      direction: GradientDirection.RightBottom,
      colors: [['#FFF7EC', 0.0], ['#FFFFFF', 1.0]]
    })
  }
}
