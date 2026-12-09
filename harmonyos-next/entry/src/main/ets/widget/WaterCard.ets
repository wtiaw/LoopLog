const waterCardStorage: LocalStorage = new LocalStorage({
  'waterCurrent': 1450,
  'waterTarget': 2000,
  'waterPercent': 72,
  'waterStep1': 200,
  'waterStep2': 300,
  'waterGoalReached': false
} as Record<string, Object>);

@Entry(waterCardStorage)
@Component
struct WaterCard {
  @LocalStorageProp('waterCurrent') waterCurrent: number = 1450;
  @LocalStorageProp('waterTarget') waterTarget: number = 2000;
  @LocalStorageProp('waterPercent') waterPercent: number = 72;
  @LocalStorageProp('waterStep1') waterStep1: number = 200;
  @LocalStorageProp('waterStep2') waterStep2: number = 300;
  @LocalStorageProp('waterGoalReached') waterGoalReached: boolean = false;

  private isGoalReached(): boolean {
    return this.waterGoalReached || (this.waterTarget > 0 && this.waterCurrent >= this.waterTarget);
  }

  private openApp(): void {
    postCardAction(this, {
      action: 'router',
      abilityName: 'EntryAbility',
      params: {
        targetTab: 'habits'
      }
    });
  }

  private addWater(ml: number): void {
    postCardAction(this, {
      action: 'message',
      params: {
        action: 'ADD_WATER',
        ml: ml
      }
    });
  }

  build() {
    Column() {
      // Header: Squircle Water Icon + Title + Percentage Pill
      Row() {
        Stack({ alignContent: Alignment.Center }) {
          Row()
            .width(26)
            .height(26)
            .backgroundColor(this.isGoalReached() ? '#E5F2EE' : '#E6F2FC')
            .borderRadius(8)
            .border({ width: 1, color: this.isGoalReached() ? '#C4E0D8' : '#C6E0F5' })

          // Minimal geometric water drop
          Column()
            .width(10)
            .height(12)
            .backgroundColor(this.isGoalReached() ? '#5B9A8B' : '#5B9BD5')
            .borderRadius({ topLeft: 2, topRight: 8, bottomLeft: 6, bottomRight: 6 })
            .rotate({ angle: -45 })
        }
        .width(26)
        .height(26)

        Text('每日喝水')
          .fontSize(13)
          .fontWeight(FontWeight.Bold)
          .fontColor('#2F2925')
          .maxLines(1)
          .textOverflow({ overflow: TextOverflow.Ellipsis })
          .layoutWeight(1)
          .margin({ left: 8 })

        Text(this.isGoalReached() ? '✓ 已达标' : `${this.waterPercent}%`)
          .fontSize(11)
          .fontWeight(FontWeight.Bold)
          .fontColor(this.isGoalReached() ? '#5B9A8B' : '#5B9BD5')
          .padding({ left: 8, right: 8, top: 2, bottom: 2 })
          .backgroundColor(this.isGoalReached() ? '#E5F2EE' : '#E6F2FC')
          .borderRadius(999)
          .maxLines(1)
      }
      .width('100%')
      .alignItems(VerticalAlign.Center)
      .onClick(() => {
        this.openApp();
      })

      // Center Hero Metric + Thick Rounded Progress Bar
      Column({ space: 8 }) {
        Row({ space: 4 }) {
          Text(String(this.waterCurrent))
            .fontSize(28)
            .fontWeight(FontWeight.Bold)
            .fontColor(this.isGoalReached() ? '#5B9A8B' : '#5B9BD5')
            .maxLines(1)

          Text(`/ ${this.waterTarget} ml`)
            .fontSize(11)
            .fontColor('#7A7068')
            .maxLines(1)
            .margin({ bottom: 3 })
        }
        .width('100%')
        .alignItems(VerticalAlign.Bottom)

        // Thick Rounded Progress Track & Gradient Fill
        Stack({ alignContent: Alignment.Start }) {
          Row()
            .width('100%')
            .height(10)
            .backgroundColor(this.isGoalReached() ? '#E5F2EE' : '#E1EFFB')
            .borderRadius(5)

          Row()
            .width(`${Math.min(100, Math.max(4, this.waterPercent))}%`)
            .height(10)
            .borderRadius(5)
            .linearGradient({
              direction: GradientDirection.Right,
              colors: this.isGoalReached()
                ? [['#74B2A3', 0.0], ['#5B9A8B', 1.0]]
                : [['#74B3E8', 0.0], ['#5B9BD5', 1.0]]
            })
        }
        .width('100%')
        .height(10)
      }
      .width('100%')
      .layoutWeight(1)
      .justifyContent(FlexAlign.Center)
      .onClick(() => {
        this.openApp();
      })

      // Bottom Quick Add Buttons (+200 / +300)
      Row({ space: 8 }) {
        Button(`+${this.waterStep1}`)
          .layoutWeight(1)
          .height(32)
          .fontSize(12)
          .fontWeight(FontWeight.Bold)
          .fontColor('#5B9BD5')
          .backgroundColor('#E6F2FC')
          .borderRadius(999)
          .border({ width: 1, color: '#C6E0F5' })
          .padding(0)
          .onClick(() => {
            this.addWater(this.waterStep1);
          })

        Button(`+${this.waterStep2}`)
          .layoutWeight(1)
          .height(32)
          .fontSize(12)
          .fontWeight(FontWeight.Bold)
          .fontColor('#FFFFFF')
          .backgroundColor('#5B9BD5')
          .borderRadius(999)
          .padding(0)
          .onClick(() => {
            this.addWater(this.waterStep2);
          })
      }
      .width('100%')
    }
    .width('100%')
    .height('100%')
    .padding({ left: 13, right: 13, top: 12, bottom: 12 })
    .borderRadius(24)
    .border({ width: 1, color: this.isGoalReached() ? '#C8E2DA' : '#DCEBF8' })
    .linearGradient({
      direction: GradientDirection.RightBottom,
      colors: this.isGoalReached()
        ? [['#EEF7F4', 0.0], ['#FFFFFF', 1.0]]
        : [['#F1F8FF', 0.0], ['#FFFFFF', 1.0]]
    })
  }
}
