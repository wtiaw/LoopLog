import { curves } from '@kit.ArkUI';
import { ConfigurationConstant } from '@kit.AbilityKit';
import {
  AppSettingsModel,
  LoopLogSnapshot,
} from '../model/LoopLogModels';
import { LoopLogStore } from '../data/LoopLogStore';
import {
  getPalette,
  resolveThemeIsDark,
  WARM_CARD_RADIUS,
  WARM_HEADER_HEIGHT,
  WarmPalette,
} from '../theme/WarmSoftTheme';
import { HabitsTab } from '../components/HabitsTab';
import { TrainTab } from '../components/TrainTab';
import { BodyTab } from '../components/BodyTab';
import { TrackTab } from '../components/TrackTab';

type TabId = 'habits' | 'train' | 'body' | 'track';

interface NavTabSpec {
  id: TabId;
  label: string;
  activeColor: string;
  pillColor: string;
}

interface GuideSlideData {
  tag: string;
  title: string;
  description: string;
  tip: string;
  accentIsWorkout: boolean;
}

const GUIDE_SLIDES: GuideSlideData[] = [
  {
    tag: '习惯打卡与左滑编辑',
    title: '单击今日打卡 · 左滑编辑与删除',
    description: '5 日矩阵一目了然：单击最右侧「今」立刻打勾，长按过去日期补卡；在任意卡片或条目上向左滑动，立刻露出「编辑 / 删除」操作按钮。',
    tip: '提示：滑动顶部日期标尺可随时回看更早记录',
    accentIsWorkout: false,
  },
  {
    tag: '日常组件',
    title: '喝水波浪累加 · 用药分时段打卡',
    description: '点右上角「+ 新建」即可按需添加每日喝水与定时用药组件，一键累加杯量、按饭前/饭后精准记下实际服药时间。',
    tip: '提示：点喝水进度可查今日明细，左滑任意卡片即可编辑或删除',
    accentIsWorkout: false,
  },
  {
    tag: '训记联动',
    title: '打勾自动倒计时 · 练完同步习惯',
    description: '内置常见部位动作库与模板；每做完一组勾一下，组间休息悬浮条自动开始倒计时，结束训练自动完成「力量训练」打卡。',
    tip: '提示：支持在空模板页一键导入推 / 拉 / 腿分化模板',
    accentIsWorkout: true,
  },
  {
    tag: '身体与轨迹',
    title: '多源体测曲线 · 纯只读全景日历',
    description: '支持体重、体脂趋势与身体围度记录，支持 CSV 导入；「轨迹」页只读汇总每日习惯、训记与体测足迹。',
    tip: '提示：可在「轨迹 → 设置」中按需开启或隐藏训记/身体模块',
    accentIsWorkout: false,
  },
];

@Component
struct WarmTabIcon {
  @Prop tabId: TabId = 'habits';
  @Prop @Watch('onRedrawNeeded') tint: string = '#5B9A8B';
  @Prop @Watch('onRedrawNeeded') showTrainDot: boolean = true;
  @Prop @Watch('onRedrawNeeded') showBodyDot: boolean = true;
  @Prop workoutDotColor: string = '#E8835C';
  @Prop habitDotColor: string = '#5B9A8B';
  @Prop waterDotColor: string = '#5B9BD5';

  private settings: RenderingContextSettings = new RenderingContextSettings(true);
  private ctx: CanvasRenderingContext2D = new CanvasRenderingContext2D(this.settings);

  onRedrawNeeded(): void {
    this.drawIcon();
  }

  private drawIcon(): void {
    const c: CanvasRenderingContext2D = this.ctx;
    const w: number = 20;
    const h: number = 20;
    c.clearRect(0, 0, w, h);
    c.strokeStyle = this.tint;
    c.fillStyle = this.tint;
    c.lineWidth = 2.0;
    c.lineCap = 'round';
    c.lineJoin = 'round';

    if (this.tabId === 'habits') {
      c.beginPath();
      c.arc(10, 10, 7.2, 0, Math.PI * 2);
      c.stroke();

      c.beginPath();
      c.moveTo(6.6, 10.3);
      c.lineTo(9.1, 12.8);
      c.lineTo(13.6, 7.6);
      c.stroke();
    } else if (this.tabId === 'train') {
      c.beginPath();
      c.moveTo(6.2, 10);
      c.lineTo(13.8, 10);
      c.stroke();

      c.beginPath();
      c.roundRect(2.6, 6.5, 2.8, 7.0, 1.2);
      c.stroke();

      c.beginPath();
      c.roundRect(14.6, 6.5, 2.8, 7.0, 1.2);
      c.stroke();

      c.beginPath();
      c.moveTo(5.8, 5.4);
      c.lineTo(5.8, 14.6);
      c.moveTo(14.2, 5.4);
      c.lineTo(14.2, 14.6);
      c.stroke();
    } else if (this.tabId === 'body') {
      c.beginPath();
      c.moveTo(3, 15.8);
      c.lineTo(17, 15.8);
      c.stroke();

      c.beginPath();
      c.moveTo(3.6, 13.0);
      c.lineTo(7.8, 8.8);
      c.lineTo(11.4, 10.8);
      c.lineTo(16.4, 5.2);
      c.stroke();

      c.beginPath();
      c.arc(16.4, 5.2, 1.7, 0, Math.PI * 2);
      c.fill();
    } else {
      c.beginPath();
      c.roundRect(3.0, 3.8, 14.0, 13.2, 3.4);
      c.stroke();

      c.beginPath();
      c.moveTo(3.4, 8.0);
      c.lineTo(16.6, 8.0);
      c.stroke();

      c.fillStyle = this.habitDotColor;
      c.beginPath();
      c.arc(7.0, 12.4, 1.5, 0, Math.PI * 2);
      c.fill();

      if (this.showTrainDot) {
        c.fillStyle = this.workoutDotColor;
        c.beginPath();
        c.arc(10.0, 12.4, 1.5, 0, Math.PI * 2);
        c.fill();
      }
      if (this.showBodyDot) {
        c.fillStyle = this.waterDotColor;
        c.beginPath();
        c.arc(13.0, 12.4, 1.5, 0, Math.PI * 2);
        c.fill();
      }
    }
  }

  build() {
    Canvas(this.ctx)
      .width(20)
      .height(20)
      .onReady((): void => {
        this.drawIcon();
      })
  }
}

@Component
struct SplashLogoCanvas {
  @Prop habitColor: string = '#5B9A8B';
  @Prop workoutColor: string = '#E8835C';
  @Prop @Watch('onAnimTick') ringSweep: number = 0;
  @Prop @Watch('onAnimTick') checkProgress: number = 0;

  private settings: RenderingContextSettings = new RenderingContextSettings(true);
  private ctx: CanvasRenderingContext2D = new CanvasRenderingContext2D(this.settings);

  onAnimTick(): void {
    this.drawLogo();
  }

  private drawLogo(): void {
    const c: CanvasRenderingContext2D = this.ctx;
    const size: number = 72;
    c.clearRect(0, 0, size, size);
    const strokeW: number = 6.5;
    const inset: number = strokeW / 2 + 2;
    const radius: number = size / 2 - inset;
    const cx: number = size / 2;
    const cy: number = size / 2;

    c.lineWidth = strokeW;
    c.lineCap = 'round';
    c.lineJoin = 'round';

    const degToRad: number = Math.PI / 180;
    if (this.ringSweep > 0.01) {
      c.strokeStyle = this.habitColor;
      c.beginPath();
      c.arc(cx, cy, radius, -20 * degToRad, (-20 + 290 * this.ringSweep) * degToRad);
      c.stroke();

      c.strokeStyle = this.workoutColor;
      c.beginPath();
      c.arc(cx, cy, radius, -90 * degToRad, (-90 + 70 * this.ringSweep) * degToRad);
      c.stroke();
    }

    if (this.checkProgress > 0.01) {
      const p0x: number = size * 0.30;
      const p0y: number = size * 0.52;
      const p1x: number = size * 0.45;
      const p1y: number = size * 0.66;
      const p2x: number = size * 0.71;
      const p2y: number = size * 0.37;

      const d1: number = Math.hypot(p1x - p0x, p1y - p0y);
      const d2: number = Math.hypot(p2x - p1x, p2y - p1y);
      const total: number = d1 + d2;
      const drawn: number = total * this.checkProgress;

      c.strokeStyle = this.habitColor;
      c.beginPath();
      c.moveTo(p0x, p0y);
      if (drawn <= d1) {
        const t1: number = drawn / d1;
        c.lineTo(p0x + (p1x - p0x) * t1, p0y + (p1y - p0y) * t1);
      } else {
        c.lineTo(p1x, p1y);
        const t2: number = Math.min(1, (drawn - d1) / d2);
        c.lineTo(p1x + (p2x - p1x) * t2, p1y + (p2y - p1y) * t2);
      }
      c.stroke();
    }
  }

  build() {
    Canvas(this.ctx)
      .width(72)
      .height(72)
      .onReady((): void => {
        this.drawLogo();
      })
  }
}

@Entry
@Component
struct Index {
  @StorageProp('systemColorMode') systemColorMode: number = ConfigurationConstant.ColorMode.COLOR_MODE_LIGHT;
  @StorageProp('statusBarHeightVp') statusBarHeightVp: number = 36;
  @StorageProp('navBarHeightVp') navBarHeightVp: number = 16;

  @State snapshot: LoopLogSnapshot = LoopLogStore.getInstance().getSnapshot();
  @State selectedTabId: TabId = 'habits';
  @State pillOffsetX: number = 0;
  @State pillWidth: number = 78;
  @State barInnerWidth: number = 0;

  @State showSplash: boolean = true;
  @State splashOpacity: number = 1;
  @State splashHaloScale: number = 0.72;
  @State splashRingSweep: number = 0;
  @State splashCheckProgress: number = 0;
  @State splashTextOpacity: number = 0;
  @State splashTextOffsetY: number = 16;

  @State firstLaunchGuideDone: boolean = false;
  @State manualGuideOpen: boolean = false;
  @State guidePageIndex: number = 0;

  @State onboardTrainEnabled: boolean = true;
  @State onboardBodyEnabled: boolean = true;

  @State pendingTrainTemplateId: string = '';
  @State isLiveWorkoutOpen: boolean = false;

  private unsubscribeStore: (() => void) | undefined = undefined;
  private splashTimerId: number = -1;
  private guideSwiperController: SwiperController = new SwiperController();

  aboutToAppear(): void {
    this.snapshot = LoopLogStore.getInstance().getSnapshot();
    this.onboardTrainEnabled = this.snapshot.settings.trainEnabled;
    this.onboardBodyEnabled = this.snapshot.settings.bodyEnabled;
    this.unsubscribeStore = LoopLogStore.getInstance().subscribe((snap: LoopLogSnapshot): void => {
      this.onSnapshotChanged(snap);
    });
    this.runSplashSequence();
  }

  aboutToDisappear(): void {
    if (this.unsubscribeStore !== undefined) {
      this.unsubscribeStore();
      this.unsubscribeStore = undefined;
    }
    if (this.splashTimerId >= 0) {
      clearInterval(this.splashTimerId);
      this.splashTimerId = -1;
    }
  }

  private onSnapshotChanged(snap: LoopLogSnapshot): void {
    this.snapshot = snap;
    const tabs: NavTabSpec[] = this.getVisibleTabs();
    const stillVisible: boolean = tabs.some((t: NavTabSpec): boolean => t.id === this.selectedTabId);
    if (!stillVisible) {
      this.selectTab('habits', tabs);
    } else {
      this.syncPillGeometry(tabs, false);
    }
  }

  private runSplashSequence(): void {
    const startMs: number = Date.now();
    this.getUIContext().animateTo(
      { duration: 520, curve: curves.springMotion(0.35, 0.65) },
      (): void => {
        this.splashHaloScale = 1.0;
      },
    );
    this.splashTimerId = setInterval((): void => {
      const elapsed: number = Date.now() - startMs;
      this.splashRingSweep = Math.min(1, elapsed / 460);
      if (elapsed >= 200) {
        this.splashCheckProgress = Math.min(1, (elapsed - 200) / 340);
      }
      if (elapsed >= 220 && this.splashTextOpacity === 0) {
        this.getUIContext().animateTo(
          { duration: 360, curve: Curve.EaseOut },
          (): void => {
            this.splashTextOpacity = 1;
            this.splashTextOffsetY = 0;
          },
        );
      }
      if (elapsed >= 1200) {
        if (this.splashTimerId >= 0) {
          clearInterval(this.splashTimerId);
          this.splashTimerId = -1;
        }
        this.getUIContext().animateTo(
          { duration: 280, curve: Curve.EaseOut },
          (): void => {
            this.splashOpacity = 0;
          },
        );
        setTimeout((): void => {
          this.showSplash = false;
        }, 290);
      }
    }, 16);
  }

  private getIsDark(): boolean {
    return resolveThemeIsDark(this.snapshot.settings.themeMode, this.systemColorMode);
  }

  private getPalette(): WarmPalette {
    return getPalette(this.getIsDark());
  }

  private getVisibleTabs(): NavTabSpec[] {
    const p: WarmPalette = this.getPalette();
    const list: NavTabSpec[] = [
      {
        id: 'habits',
        label: '习惯',
        activeColor: p.habit,
        pillColor: p.habitSoft,
      },
    ];
    if (this.snapshot.settings.trainEnabled) {
      list.push({
        id: 'train',
        label: '训记',
        activeColor: p.workout,
        pillColor: p.workoutSoft,
      });
    }
    if (this.snapshot.settings.bodyEnabled) {
      list.push({
        id: 'body',
        label: '身体',
        activeColor: p.habit,
        pillColor: p.habitSoft,
      });
    }
    list.push({
      id: 'track',
      label: '轨迹',
      activeColor: p.habit,
      pillColor: p.habitSoft,
    });
    return list;
  }

  private getSelectedTabIndex(tabs: NavTabSpec[]): number {
    for (let i: number = 0; i < tabs.length; i++) {
      if (tabs[i].id === this.selectedTabId) {
        return i;
      }
    }
    return 0;
  }

  private syncPillGeometry(tabs: NavTabSpec[], animate: boolean): void {
    if (this.barInnerWidth <= 0 || tabs.length === 0) {
      return;
    }
    const idx: number = this.getSelectedTabIndex(tabs);
    const slotW: number = this.barInnerWidth / tabs.length;
    const targetX: number = slotW * idx;
    if (animate) {
      this.getUIContext().animateTo(
        { duration: 360, curve: curves.springMotion(0.32, 0.72) },
        (): void => {
          this.pillWidth = slotW;
          this.pillOffsetX = targetX;
        },
      );
    } else {
      this.pillWidth = slotW;
      this.pillOffsetX = targetX;
    }
  }

  private selectTab(tabId: TabId, tabs: NavTabSpec[]): void {
    this.selectedTabId = tabId;
    this.syncPillGeometry(tabs, true);
  }

  private buildUpdatedSettings(
    trainEnabled: boolean,
    bodyEnabled: boolean,
    onboardingCompleted: boolean,
    guideSeen: boolean,
  ): AppSettingsModel {
    const cur: AppSettingsModel = this.snapshot.settings;
    return {
      themeMode: cur.themeMode,
      trainEnabled: trainEnabled,
      bodyEnabled: bodyEnabled,
      heightCm: cur.heightCm,
      targetWeightKg: cur.targetWeightKg,
      onboardingCompleted: onboardingCompleted,
      guideSeen: guideSeen,
    };
  }

  private finishGuide(isFirstLaunch: boolean): void {
    if (isFirstLaunch) {
      this.firstLaunchGuideDone = true;
      const next: AppSettingsModel = this.buildUpdatedSettings(
        this.snapshot.settings.trainEnabled,
        this.snapshot.settings.bodyEnabled,
        this.snapshot.settings.onboardingCompleted,
        true,
      );
      LoopLogStore.getInstance().updateSettings(next);
    }
    this.manualGuideOpen = false;
    this.guidePageIndex = 0;
  }

  private confirmOnboarding(): void {
    const next: AppSettingsModel = this.buildUpdatedSettings(
      this.onboardTrainEnabled,
      this.onboardBodyEnabled,
      true,
      true,
    );
    LoopLogStore.getInstance().updateSettings(next);
  }

  @Builder
  private buildFloatingBottomBar(tabs: NavTabSpec[], palette: WarmPalette) {
    Column() {
      Stack({ alignContent: Alignment.Start }) {
        // Sliding animated active pill
        Row()
          .width(this.pillWidth)
          .height('100%')
          .borderRadius(25)
          .backgroundColor(tabs[this.getSelectedTabIndex(tabs)].pillColor)
          .translate({ x: this.pillOffsetX })

        Row() {
          ForEach(tabs, (tab: NavTabSpec): void => {
            Column({ space: 2 }) {
              WarmTabIcon({
                tabId: tab.id,
                tint: this.selectedTabId === tab.id ? tab.activeColor : palette.textSecondary,
                showTrainDot: this.snapshot.settings.trainEnabled,
                showBodyDot: this.snapshot.settings.bodyEnabled,
                workoutDotColor: palette.workout,
                habitDotColor: palette.habit,
                waterDotColor: palette.water,
              })
              Text(tab.label)
                .fontSize(11)
                .fontWeight(this.selectedTabId === tab.id ? FontWeight.Bold : FontWeight.Medium)
                .fontColor(this.selectedTabId === tab.id ? tab.activeColor : palette.textSecondary)
                .maxLines(1)
            }
            .layoutWeight(1)
            .height('100%')
            .justifyContent(FlexAlign.Center)
            .borderRadius(25)
            .onClick((): void => {
              this.selectTab(tab.id, tabs);
            })
          }, (tab: NavTabSpec): string => tab.id)
        }
        .width('100%')
        .height('100%')
      }
      .width('100%')
      .height(50)
      .onAreaChange((_oldArea: Area, newArea: Area): void => {
        const w: number = Number(newArea.width);
        if (w > 0 && Math.abs(w - this.barInnerWidth) > 0.5) {
          this.barInnerWidth = w;
          this.syncPillGeometry(tabs, false);
        }
      })
    }
    .width('100%')
    .height(62)
    .padding(6)
    .borderRadius(32)
    .backgroundColor(palette.surface)
    .border({
      width: 1,
      color: palette.isDark ? palette.borderStrong : palette.borderSubtle,
    })
    .shadow({
      radius: 22,
      color: palette.cardShadow,
      offsetX: 0,
      offsetY: 8,
    })
  }

  @Builder
  private buildGuideSlideStage(index: number, palette: WarmPalette) {
    Column({ space: 10 }) {
      if (index === 0) {
        // 5-day matrix + swipe reveal preview
        Row({ space: 6 }) {
          ForEach(['12/5', '12/6', '12/7', '12/8', '今'], (lbl: string, idx: number): void => {
            Text(lbl)
              .width(28)
              .textAlign(TextAlign.Center)
              .fontSize(10)
              .fontWeight(idx === 4 ? FontWeight.Bold : FontWeight.Medium)
              .fontColor(idx === 4 ? palette.habit : palette.textMuted)
          })
        }
        .width('100%')
        .justifyContent(FlexAlign.End)
        .padding({ right: 8 })

        Row() {
          Column({ space: 2 }) {
            Text('睡前阅读')
              .fontSize(14)
              .fontWeight(FontWeight.Bold)
              .fontColor(palette.textPrimary)
            Text('每天 · 连续 8 天')
              .fontSize(11)
              .fontColor(palette.textSecondary)
          }
          .layoutWeight(1)
          .alignItems(HorizontalAlign.Start)

          Row({ space: 6 }) {
            ForEach([true, true, false, true, true], (done: boolean): void => {
              Stack({ alignContent: Alignment.Center }) {
                if (done) {
                  Text('✓')
                    .fontSize(13)
                    .fontWeight(FontWeight.Bold)
                    .fontColor(palette.onAccent)
                }
              }
              .width(28)
              .height(28)
              .borderRadius(10)
              .backgroundColor(done ? palette.habit : palette.surfaceMuted)
            })
          }
        }
        .width('100%')
        .padding({ left: 12, right: 8, top: 10, bottom: 10 })
        .borderRadius(16)
        .backgroundColor(palette.surface)

        Row({ space: 6 }) {
          Text('← 左滑卡片或行')
            .fontSize(11)
            .fontColor(palette.textSecondary)
            .layoutWeight(1)
          Text('编辑')
            .fontSize(11)
            .fontWeight(FontWeight.Bold)
            .fontColor(palette.onAccent)
            .padding({ left: 12, right: 12, top: 6, bottom: 6 })
            .borderRadius(12)
            .backgroundColor(palette.habit)
          Text('删除')
            .fontSize(11)
            .fontWeight(FontWeight.Bold)
            .fontColor(palette.onAccent)
            .padding({ left: 12, right: 12, top: 6, bottom: 6 })
            .borderRadius(12)
            .backgroundColor(palette.danger)
        }
        .width('100%')
        .padding({ left: 12, right: 10, top: 8, bottom: 8 })
        .borderRadius(16)
        .backgroundColor(palette.surface)
      } else if (index === 1) {
        // Water & Med cards preview
        Column({ space: 8 }) {
          Row() {
            Text('每日喝水')
              .fontSize(13)
              .fontWeight(FontWeight.Bold)
              .fontColor(palette.textPrimary)
            Blank()
            Text('1450 / 2000 ml')
              .fontSize(13)
              .fontWeight(FontWeight.Bold)
              .fontColor(palette.water)
          }
          .width('100%')

          Stack({ alignContent: Alignment.Start }) {
            Row()
              .width('100%')
              .height(9)
              .borderRadius(999)
              .backgroundColor(palette.waterSoft)
            Row()
              .width('72%')
              .height(9)
              .borderRadius(999)
              .backgroundColor(palette.water)
          }
          .width('100%')

          Row({ space: 6 }) {
            Text('+200').fontSize(11).fontWeight(FontWeight.Bold).fontColor(palette.water)
              .padding({ left: 12, right: 12, top: 5, bottom: 5 })
              .borderRadius(999).backgroundColor(palette.waterSoft)
            Text('+300 ml').fontSize(11).fontWeight(FontWeight.Bold).fontColor(palette.onAccent)
              .padding({ left: 12, right: 12, top: 5, bottom: 5 })
              .borderRadius(999).backgroundColor(palette.water)
            Text('+500').fontSize(11).fontWeight(FontWeight.Bold).fontColor(palette.textPrimary)
              .padding({ left: 12, right: 12, top: 5, bottom: 5 })
              .borderRadius(999).backgroundColor(palette.surfaceMuted)
          }
        }
        .width('100%')
        .padding(12)
        .borderRadius(16)
        .backgroundColor(palette.surface)

        Row() {
          Row({ space: 6 }) {
            Text('07:30').fontSize(12).fontWeight(FontWeight.Bold).fontColor(palette.textPrimary)
            Text('饭前').fontSize(10).fontWeight(FontWeight.Bold).fontColor(palette.textSecondary)
              .padding({ left: 6, right: 6, top: 2, bottom: 2 }).borderRadius(999).backgroundColor(palette.surfaceMuted)
            Text('护胃药 2粒').fontSize(12).fontColor(palette.textPrimary)
          }
          Blank()
          Text('✓ 07:34')
            .fontSize(12)
            .fontWeight(FontWeight.Bold)
            .fontColor(palette.habit)
        }
        .width('100%')
        .padding({ left: 12, right: 12, top: 10, bottom: 10 })
        .borderRadius(16)
        .backgroundColor(palette.habitSoft)
      } else if (index === 2) {
        // Live workout + Rest bar preview
        Column({ space: 8 }) {
          Row() {
            Text('1. 平板杠铃卧推')
              .fontSize(13)
              .fontWeight(FontWeight.Bold)
              .fontColor(palette.textPrimary)
            Blank()
            Text('⏱ 休 90s')
              .fontSize(11)
              .fontColor(palette.textSecondary)
          }
          .width('100%')

          Row({ space: 8 }) {
            Text('1').fontSize(12).fontWeight(FontWeight.Bold).fontColor(palette.habit).width(20).textAlign(TextAlign.Center)
            Text('80 kg').fontSize(12).fontWeight(FontWeight.Bold).fontColor(palette.textPrimary).layoutWeight(1)
            Text('8 次').fontSize(12).fontWeight(FontWeight.Bold).fontColor(palette.textPrimary).layoutWeight(1)
            Text('✓')
              .fontSize(12)
              .fontWeight(FontWeight.Bold)
              .fontColor(palette.onAccent)
              .padding({ left: 10, right: 10, top: 4, bottom: 4 })
              .borderRadius(999)
              .backgroundColor(palette.habit)
          }
          .width('100%')
          .padding({ left: 8, right: 8, top: 7, bottom: 7 })
          .borderRadius(12)
          .backgroundColor(palette.habitSoft)
        }
        .width('100%')
        .padding(12)
        .borderRadius(16)
        .backgroundColor(palette.surface)

        Row() {
          Column({ space: 2 }) {
            Text('组间休息 · 平板杠铃卧推')
              .fontSize(11)
              .fontColor(palette.onFloatingBar)
              .opacity(0.75)
            Text('01:02')
              .fontSize(18)
              .fontWeight(FontWeight.Bold)
              .fontColor(palette.onFloatingBar)
          }
          .alignItems(HorizontalAlign.Start)
          Blank()
          Row({ space: 6 }) {
            Text('-15s').fontSize(11).fontWeight(FontWeight.Bold).fontColor(palette.onFloatingBar)
              .padding({ left: 10, right: 10, top: 6, bottom: 6 })
              .borderRadius(999).backgroundColor('#29FFFFFF')
            Text('+15s').fontSize(11).fontWeight(FontWeight.Bold).fontColor(palette.onFloatingBar)
              .padding({ left: 10, right: 10, top: 6, bottom: 6 })
              .borderRadius(999).backgroundColor('#29FFFFFF')
            Text('跳过').fontSize(11).fontWeight(FontWeight.Bold).fontColor(palette.onAccent)
              .padding({ left: 10, right: 10, top: 6, bottom: 6 })
              .borderRadius(999).backgroundColor(palette.workout)
          }
        }
        .width('100%')
        .padding({ left: 14, right: 12, top: 10, bottom: 10 })
        .borderRadius(18)
        .backgroundColor(palette.floatingBar)
      } else {
        // Body + Track calendar preview
        Column({ space: 8 }) {
          Row({ space: 8 }) {
            Column({ space: 2 }) {
              Text('71.4 kg').fontSize(16).fontWeight(FontWeight.Bold).fontColor(palette.textPrimary)
              Text('BMI 23.1 · ↓0.4').fontSize(10).fontColor(palette.habit)
            }
            .layoutWeight(1)
            .padding(10)
            .borderRadius(14)
            .backgroundColor(palette.surface)

            Column({ space: 2 }) {
              Text('16.2 %').fontSize(16).fontWeight(FontWeight.Bold).fontColor(palette.textPrimary)
              Text('体脂 · ↓0.3%').fontSize(10).fontColor(palette.workout)
            }
            .layoutWeight(1)
            .padding(10)
            .borderRadius(14)
            .backgroundColor(palette.surface)
          }
          .width('100%')

          Row({ space: 8 }) {
            ForEach(['7', '8', '9', '10', '11'], (dayStr: string, idx: number): void => {
              Column({ space: 4 }) {
                Text(dayStr)
                  .fontSize(12)
                  .fontWeight(idx === 2 ? FontWeight.Bold : FontWeight.Medium)
                  .fontColor(idx === 2 ? palette.habit : palette.textPrimary)
                Row({ space: 3 }) {
                  Row().width(5).height(5).borderRadius(999).backgroundColor(palette.habit)
                  if (idx % 2 === 0) {
                    Row().width(5).height(5).borderRadius(999).backgroundColor(palette.workout)
                  }
                  if (idx === 2 || idx === 4) {
                    Row().width(5).height(5).borderRadius(999).backgroundColor(palette.water)
                  }
                }
              }
              .layoutWeight(1)
              .padding({ top: 8, bottom: 8 })
              .borderRadius(12)
              .backgroundColor(idx === 2 ? palette.habitSoft : palette.surface)
            })
          }
          .width('100%')
        }
        .width('100%')
      }
    }
    .width('100%')
    .height(236)
    .padding(16)
    .justifyContent(FlexAlign.Center)
    .borderRadius(26)
    .backgroundColor(palette.surfaceMuted)
    .border({ width: 1, color: palette.borderSubtle })
  }

  @Builder
  private buildGuideOverlay(isFirstLaunch: boolean, palette: WarmPalette) {
    Column() {
      Row() {
        Text('LoopLog 使用指引')
          .fontSize(13)
          .fontWeight(FontWeight.Bold)
          .fontColor(palette.textSecondary)
        Blank()
        Text(isFirstLaunch ? '跳过' : '关闭')
          .fontSize(12)
          .fontWeight(FontWeight.Bold)
          .fontColor(palette.textPrimary)
          .padding({ left: 14, right: 14, top: 7, bottom: 7 })
          .borderRadius(999)
          .backgroundColor(palette.surfaceMuted)
          .onClick((): void => {
            this.finishGuide(isFirstLaunch);
          })
      }
      .width('100%')
      .height(WARM_HEADER_HEIGHT)

      Swiper(this.guideSwiperController) {
        ForEach(GUIDE_SLIDES, (slide: GuideSlideData, idx: number): void => {
          Column({ space: 14 }) {
            this.buildGuideSlideStage(idx, palette)

            Text(slide.tag)
              .fontSize(11)
              .fontWeight(FontWeight.Bold)
              .fontColor(slide.accentIsWorkout ? palette.workout : palette.habit)
              .padding({ left: 12, right: 12, top: 4, bottom: 4 })
              .borderRadius(999)
              .backgroundColor(slide.accentIsWorkout ? palette.workoutSoft : palette.habitSoft)
              .margin({ top: 6 })

            Text(slide.title)
              .fontSize(20)
              .fontWeight(FontWeight.Bold)
              .fontColor(palette.textPrimary)
              .textAlign(TextAlign.Center)

            Text(slide.description)
              .fontSize(14)
              .fontColor(palette.textSecondary)
              .textAlign(TextAlign.Center)
              .lineHeight(21)
              .padding({ left: 8, right: 8 })

            Text(slide.tip)
              .fontSize(12)
              .fontWeight(FontWeight.Medium)
              .fontColor(palette.habit)
              .textAlign(TextAlign.Center)
          }
          .width('100%')
          .height('100%')
          .justifyContent(FlexAlign.Center)
          .padding({ left: 4, right: 4 })
        }, (slide: GuideSlideData): string => slide.tag)
      }
      .layoutWeight(1)
      .width('100%')
      .indicator(false)
      .loop(false)
      .onChange((index: number): void => {
        this.guidePageIndex = index;
      })

      Row() {
        Row({ space: 6 }) {
          ForEach(GUIDE_SLIDES, (_slide: GuideSlideData, idx: number): void => {
            Row()
              .width(this.guidePageIndex === idx ? 20 : 7)
              .height(7)
              .borderRadius(999)
              .backgroundColor(this.guidePageIndex === idx ? palette.habit : palette.borderStrong)
          })
        }
        Blank()
        Text(this.guidePageIndex === GUIDE_SLIDES.length - 1 ? '开始使用' : '下一步')
          .fontSize(13)
          .fontWeight(FontWeight.Bold)
          .fontColor(palette.onAccent)
          .padding({ left: 18, right: 18, top: 10, bottom: 10 })
          .borderRadius(999)
          .backgroundColor(palette.habit)
          .onClick((): void => {
            if (this.guidePageIndex >= GUIDE_SLIDES.length - 1) {
              this.finishGuide(isFirstLaunch);
            } else {
              this.guideSwiperController.showNext();
            }
          })
      }
      .width('100%')
      .padding({ top: 12, bottom: 10 })
    }
    .width('100%')
    .height('100%')
    .backgroundColor(palette.canvas)
    .padding({
      left: 20,
      right: 20,
      top: this.statusBarHeightVp + 8,
      bottom: this.navBarHeightVp + 12,
    })
  }

  @Builder
  private buildOnboardingOverlay(palette: WarmPalette) {
    Stack({ alignContent: Alignment.Bottom }) {
      Column()
        .width('100%')
        .height('100%')
        .backgroundColor('#66000000')
        .onClick((): void => {
          this.confirmOnboarding();
        })

      Column({ space: 12 }) {
        Row()
          .width(40)
          .height(4)
          .borderRadius(999)
          .backgroundColor(palette.borderStrong)
          .alignSelf(ItemAlign.Center)
          .margin({ bottom: 4 })

        Text('选择需要记录的模块')
          .fontSize(20)
          .fontWeight(FontWeight.Bold)
          .fontColor(palette.textPrimary)
          .width('100%')

        // Core Habit module (locked)
        Row() {
          Column({ space: 2 }) {
            Text('日常习惯')
              .fontSize(15)
              .fontWeight(FontWeight.Bold)
              .fontColor(palette.textPrimary)
            Text('核心必选')
              .fontSize(12)
              .fontColor(palette.textSecondary)
          }
          .alignItems(HorizontalAlign.Start)
          Blank()
          Toggle({ type: ToggleType.Switch, isOn: true })
            .selectedColor(palette.habit)
            .enabled(false)
        }
        .width('100%')
        .padding({ left: 14, right: 14, top: 12, bottom: 12 })
        .borderRadius(18)
        .backgroundColor(palette.canvas)
        .border({ width: 1, color: palette.borderSubtle })

        // Optional Train module
        Row() {
          Column({ space: 2 }) {
            Text('力量训练（训记）')
              .fontSize(15)
              .fontWeight(FontWeight.Bold)
              .fontColor(palette.textPrimary)
            Text('分化模板、动作库与组间计时')
              .fontSize(12)
              .fontColor(palette.textSecondary)
          }
          .alignItems(HorizontalAlign.Start)
          Blank()
          Toggle({ type: ToggleType.Switch, isOn: this.onboardTrainEnabled })
            .selectedColor(palette.workout)
            .onChange((isOn: boolean): void => {
              this.onboardTrainEnabled = isOn;
            })
        }
        .width('100%')
        .padding({ left: 14, right: 14, top: 12, bottom: 12 })
        .borderRadius(18)
        .backgroundColor(palette.canvas)
        .border({ width: 1, color: palette.borderSubtle })

        // Optional Body module
        Row() {
          Column({ space: 2 }) {
            Text('身体数据')
              .fontSize(15)
              .fontWeight(FontWeight.Bold)
              .fontColor(palette.textPrimary)
            Text('体重、体脂趋势与身体围度')
              .fontSize(12)
              .fontColor(palette.textSecondary)
          }
          .alignItems(HorizontalAlign.Start)
          Blank()
          Toggle({ type: ToggleType.Switch, isOn: this.onboardBodyEnabled })
            .selectedColor(palette.habit)
            .onChange((isOn: boolean): void => {
              this.onboardBodyEnabled = isOn;
            })
        }
        .width('100%')
        .padding({ left: 14, right: 14, top: 12, bottom: 12 })
        .borderRadius(18)
        .backgroundColor(palette.canvas)
        .border({ width: 1, color: palette.borderSubtle })

        Button('进入 LoopLog')
          .width('100%')
          .height(46)
          .borderRadius(999)
          .backgroundColor(palette.habit)
          .fontColor(palette.onAccent)
          .fontSize(15)
          .fontWeight(FontWeight.Bold)
          .margin({ top: 4 })
          .onClick((): void => {
            this.confirmOnboarding();
          })
      }
      .width('100%')
      .padding({
        left: 20,
        right: 20,
        top: 12,
        bottom: this.navBarHeightVp + 18,
      })
      .borderRadius({ topLeft: 28, topRight: 28 })
      .backgroundColor(palette.surface)
    }
    .width('100%')
    .height('100%')
  }

  @Builder
  private buildSplashOverlay(palette: WarmPalette) {
    Column() {
      Stack({ alignContent: Alignment.Center }) {
        SplashLogoCanvas({
          habitColor: palette.habit,
          workoutColor: palette.workout,
          ringSweep: this.splashRingSweep,
          checkProgress: this.splashCheckProgress,
        })
      }
      .width(116)
      .height(116)
      .borderRadius(999)
      .backgroundColor(palette.habitSoft)
      .scale({ x: this.splashHaloScale, y: this.splashHaloScale })

      Text('LoopLog')
        .fontSize(30)
        .fontWeight(FontWeight.Bold)
        .fontColor(palette.textPrimary)
        .margin({ top: 22 })
        .opacity(this.splashTextOpacity)
        .translate({ y: this.splashTextOffsetY })

      Text('习惯 · 训记 · 身体 · 轨迹')
        .fontSize(12)
        .letterSpacing(1.5)
        .fontColor(palette.textSecondary)
        .margin({ top: 8 })
        .opacity(this.splashTextOpacity)
        .translate({ y: this.splashTextOffsetY })
    }
    .width('100%')
    .height('100%')
    .justifyContent(FlexAlign.Center)
    .padding({ bottom: 32 })
    .backgroundColor(palette.canvas)
    .opacity(this.splashOpacity)
  }

  private isFirstLaunchGuideVisible(): boolean {
    return !this.showSplash &&
      !this.snapshot.settings.onboardingCompleted &&
      !this.snapshot.settings.guideSeen &&
      !this.firstLaunchGuideDone;
  }

  private isOnboardingVisible(): boolean {
    return !this.showSplash &&
      !this.snapshot.settings.onboardingCompleted &&
      (this.firstLaunchGuideDone || this.snapshot.settings.guideSeen);
  }

  private handleQuickStartFromHabits(templateHint?: string): void {
    if (this.snapshot.settings.trainEnabled) {
      this.pendingTrainTemplateId = templateHint ?? '__RECOMMENDED__';
      this.selectTab('train', this.getVisibleTabs());
    }
  }

  build() {
    Stack({ alignContent: Alignment.Bottom }) {
      // Main tab content area inside Stack
      Stack() {
        Column() {
          HabitsTab({
            snapshot: this.snapshot,
            isDark: this.getIsDark(),
            onQuickStartWorkout: (templateHint?: string): void => {
              this.handleQuickStartFromHabits(templateHint);
            },
          })
        }
        .width('100%')
        .height('100%')
        .visibility(this.selectedTabId === 'habits' ? Visibility.Visible : Visibility.None)

        if (this.snapshot.settings.trainEnabled) {
          Column() {
            TrainTab({
              snapshot: this.snapshot,
              isDark: this.getIsDark(),
              pendingTemplateId: this.pendingTrainTemplateId,
              onConsumedPendingTemplate: (): void => {
                this.pendingTrainTemplateId = '';
              },
              onLiveOverlayChange: (open: boolean): void => {
                this.isLiveWorkoutOpen = open;
              },
            })
          }
          .width('100%')
          .height('100%')
          .visibility(this.selectedTabId === 'train' ? Visibility.Visible : Visibility.None)
        }

        if (this.snapshot.settings.bodyEnabled) {
          Column() {
            BodyTab({
              snapshot: this.snapshot,
              isDark: this.getIsDark(),
            })
          }
          .width('100%')
          .height('100%')
          .visibility(this.selectedTabId === 'body' ? Visibility.Visible : Visibility.None)
        }

        Column() {
          TrackTab({
            snapshot: this.snapshot,
            isDark: this.getIsDark(),
            onOpenGuide: (): void => {
              this.guidePageIndex = 0;
              this.manualGuideOpen = true;
            },
          })
        }
        .width('100%')
        .height('100%')
        .visibility(this.selectedTabId === 'track' ? Visibility.Visible : Visibility.None)
      }
      .width('100%')
      .height('100%')
      .padding({ top: this.statusBarHeightVp })
      .backgroundColor(this.getPalette().canvas)

      // Floating bottom pill bar (hidden during live workout full-screen overlay)
      if (!this.isLiveWorkoutOpen) {
        Column() {
          this.buildFloatingBottomBar(this.getVisibleTabs(), this.getPalette())
        }
        .width('100%')
        .padding({
          left: 16,
          right: 16,
          top: 16,
          bottom: this.navBarHeightVp + 10,
        })
        .linearGradient({
          angle: 180,
          colors: [
            [this.getPalette().isDark ? '#001D1916' : '#00FBF8F3', 0.0],
            [this.getPalette().canvas, 0.52],
            [this.getPalette().canvas, 1.0],
          ],
        })
      }

      // 1-step Onboarding Module Picker
      if (this.isOnboardingVisible()) {
        this.buildOnboardingOverlay(this.getPalette())
      }

      // 4-slide Interactive Guide Overlay
      if (this.isFirstLaunchGuideVisible() || this.manualGuideOpen) {
        this.buildGuideOverlay(this.isFirstLaunchGuideVisible(), this.getPalette())
      }

      // Warm Soft Launch Splash Overlay
      if (this.showSplash) {
        this.buildSplashOverlay(this.getPalette())
      }
    }
    .width('100%')
    .height('100%')
    .backgroundColor(this.getPalette().canvas)
  }
}
