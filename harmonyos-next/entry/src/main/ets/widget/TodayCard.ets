interface TodayCardRow {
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

const DEFAULT_TODAY_ROWS: TodayCardRow[] = [
  {
    rowId: 'today_water',
    title: '每日喝水',
    subtitle: '1450/2000ml',
    actionText: '+200ml',
    accentRole: 'water',
    done: false,
    isDue: false,
    actionType: 'ADD_WATER',
    waterMl: 200,
    targetId: 'water'
  },
  {
    rowId: 'today_med_1230',
    title: '12:30 · 维D3 2粒',
    subtitle: '饭后',
    actionText: '服药',
    accentRole: 'med_due',
    done: false,
    isDue: true,
    actionType: 'TOGGLE_MED',
    waterMl: 0,
    targetId: 'med_1230'
  },
  {
    rowId: 'today_habit_read',
    title: '睡前阅读',
    subtitle: '每天',
    actionText: '✓',
    accentRole: 'habit',
    done: true,
    isDue: false,
    actionType: 'TOGGLE_HABIT',
    waterMl: 0,
    targetId: 'habit_read'
  }
];

const todayCardStorage: LocalStorage = new LocalStorage({
  'todayDayNum': '9',
  'todayDateLabel': '12月 · 周三',
  'todayBadgeText': '2 / 3',
  'todayAllDone': false,
  'todayIso': '2026-12-09',
  'todayRows': DEFAULT_TODAY_ROWS
} as Record<string, Object>);

@Entry(todayCardStorage)
@Component
struct TodayCard {
  @LocalStorageProp('todayDayNum') todayDayNum: string = '9';
  @LocalStorageProp('todayDateLabel') todayDateLabel: string = '12月 · 周三';
  @LocalStorageProp('todayBadgeText') todayBadgeText: string = '2 / 3';
  @LocalStorageProp('todayAllDone') todayAllDone: boolean = false;
  @LocalStorageProp('todayIso') todayIso: string = '2026-12-09';
  @LocalStorageProp('todayRows') todayRows: TodayCardRow[] = DEFAULT_TODAY_ROWS;

  private openApp(): void {
    postCardAction(this, {
      action: 'router',
      abilityName: 'EntryAbility',
      params: {
        targetTab: 'habits'
      }
    });
  }

  private triggerRowAction(row: TodayCardRow): void {
    if (row.actionType === 'ADD_WATER') {
      postCardAction(this, {
        action: 'message',
        params: {
          action: 'ADD_WATER',
          ml: row.waterMl > 0 ? row.waterMl : 200
        }
      });
    } else if (row.actionType === 'TOGGLE_MED') {
      postCardAction(this, {
        action: 'message',
        params: {
          action: 'TOGGLE_MED',
          slotId: row.targetId
        }
      });
    } else if (row.actionType === 'TOGGLE_HABIT') {
      postCardAction(this, {
        action: 'message',
        params: {
          action: 'TOGGLE_HABIT',
          habitId: row.targetId,
          dateIso: this.todayIso
        }
      });
    }
  }

  private accentBarColor(role: string): string {
    if (role === 'water') {
      return '#5B9BD5';
    }
    if (role === 'med_due') {
      return '#E8835C';
    }
    if (role === 'med') {
      return '#D99B4E';
    }
    return '#5B9A8B';
  }

  private rowBackground(row: TodayCardRow): string {
    if (row.done) {
      return '#F0F8F5';
    }
    if (row.isDue) {
      return '#FFF3EE';
    }
    return '#FFFFFF';
  }

  private rowBorder(row: TodayCardRow): string {
    if (row.done) {
      return '#D6EAE2';
    }
    if (row.isDue) {
      return '#F7D8CB';
    }
    return '#EEE7DC';
  }

  private actionBg(row: TodayCardRow): string {
    if (row.actionType === 'ADD_WATER') {
      return '#5B9BD5';
    }
    if (row.actionType === 'TOGGLE_MED') {
      if (row.done) {
        return '#E5F2EE';
      }
      return row.isDue ? '#E8835C' : '#F5EFE7';
    }
    return row.done ? '#5B9A8B' : '#F5EFE7';
  }

  private actionTextColor(row: TodayCardRow): string {
    if (row.actionType === 'ADD_WATER') {
      return '#FFFFFF';
    }
    if (row.actionType === 'TOGGLE_MED') {
      if (row.done) {
        return '#5B9A8B';
      }
      return row.isDue ? '#FFFFFF' : '#2F2925';
    }
    return row.done ? '#FFFFFF' : '#2F2925';
  }

  build() {
    Column() {
      // Header: Calendar Day Squircle + Date/Title + Completion Pill
      Row() {
        Text(this.todayDayNum)
          .width(30)
          .height(30)
          .fontSize(15)
          .fontWeight(FontWeight.Bold)
          .fontColor('#3C7B6C')
          .textAlign(TextAlign.Center)
          .backgroundColor('#E2F2ED')
          .borderRadius(10)
          .border({ width: 1, color: '#C8E3DA' })

        Column({ space: 1 }) {
          Text(this.todayDateLabel)
            .fontSize(10)
            .fontColor('#7A7068')
            .maxLines(1)
            .textOverflow({ overflow: TextOverflow.Ellipsis })

          Text('今日习惯')
            .fontSize(13)
            .fontWeight(FontWeight.Bold)
            .fontColor('#2F2925')
            .maxLines(1)
            .textOverflow({ overflow: TextOverflow.Ellipsis })
        }
        .alignItems(HorizontalAlign.Start)
        .layoutWeight(1)
        .margin({ left: 9 })

        Text(this.todayBadgeText)
          .fontSize(11)
          .fontWeight(FontWeight.Bold)
          .fontColor(this.todayAllDone ? '#FFFFFF' : '#5B9A8B')
          .padding({ left: 9, right: 9, top: 3, bottom: 3 })
          .backgroundColor(this.todayAllDone ? '#5B9A8B' : '#E5F2EE')
          .borderRadius(999)
          .maxLines(1)
      }
      .width('100%')
      .alignItems(VerticalAlign.Center)
      .onClick(() => {
        this.openApp();
      })

      if (this.todayRows.length === 0) {
        Column() {
          Text('点击打开 LoopLog，新建第一个习惯')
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
        // Up to 3 top-anchored floating quick-action rows
        Column({ space: 5 }) {
          ForEach(this.todayRows.slice(0, 3), (row: TodayCardRow) => {
            Row() {
              Row()
                .width(4)
                .height(16)
                .backgroundColor(this.accentBarColor(row.accentRole))
                .borderRadius(2)
                .margin({ right: 8 })

              Text(row.title)
                .fontSize(12)
                .fontWeight(FontWeight.Bold)
                .fontColor('#2F2925')
                .maxLines(1)
                .textOverflow({ overflow: TextOverflow.Ellipsis })
                .layoutWeight(1)

              if (row.subtitle.length > 0) {
                Text(row.subtitle)
                  .fontSize(11)
                  .fontColor('#7A7068')
                  .maxLines(1)
                  .margin({ left: 6, right: 6 })
              }

              Button(row.actionText)
                .height(24)
                .constraintSize({ minWidth: 44 })
                .fontSize(11)
                .fontWeight(FontWeight.Bold)
                .fontColor(this.actionTextColor(row))
                .backgroundColor(this.actionBg(row))
                .borderRadius(999)
                .padding({ left: 9, right: 9 })
                .onClick(() => {
                  this.triggerRowAction(row);
                })
            }
            .width('100%')
            .height(33)
            .padding({ left: 10, right: 10 })
            .backgroundColor(this.rowBackground(row))
            .borderRadius(13)
            .border({ width: 1, color: this.rowBorder(row) })
            .alignItems(VerticalAlign.Center)
            .onClick(() => {
              this.triggerRowAction(row);
            })
          }, (row: TodayCardRow) => `${row.rowId}_${row.subtitle}_${row.actionText}_${row.done}_${row.isDue}`)
        }
        .width('100%')
        .layoutWeight(1)
        .margin({ top: 7 })
        .justifyContent(FlexAlign.Start)

        if (this.todayRows.length <= 2) {
          Row() {
            Text('点击卡片打开 LoopLog 查看全部习惯 ›')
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
    .border({ width: 1, color: '#D9EAE4' })
    .linearGradient({
      direction: GradientDirection.RightBottom,
      colors: [['#F2FAF7', 0.0], ['#FDFBF7', 1.0]]
    })
  }
}
