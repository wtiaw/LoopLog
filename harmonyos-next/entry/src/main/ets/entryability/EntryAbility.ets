import { AbilityConstant, Configuration, ConfigurationConstant, UIAbility, Want } from '@kit.AbilityKit';
import { hilog } from '@kit.PerformanceAnalysisKit';
import { window } from '@kit.ArkUI';
import { LoopLogStore } from '../data/LoopLogStore';
import { LoopLogSnapshot } from '../model/LoopLogModels';
import { resolveThemeIsDark } from '../theme/WarmSoftTheme';

const TAG: string = 'LoopLogEntryAbility';
const DOMAIN: number = 0x0000;

/**
 * Main HarmonyOS NEXT UIAbility bootstrapping LoopLogStore and immersive Warm Soft window styling.
 */
export default class EntryAbility extends UIAbility {
  private mainWindow: window.Window | undefined = undefined;
  private unsubscribeStore: (() => void) | undefined = undefined;

  onCreate(want: Want, launchParam: AbilityConstant.LaunchParam): void {
    const colorMode: number = this.context.config.colorMode ?? ConfigurationConstant.ColorMode.COLOR_MODE_LIGHT;
    AppStorage.setOrCreate<number>('systemColorMode', colorMode);
    AppStorage.setOrCreate<number>('statusBarHeightVp', 36);
    AppStorage.setOrCreate<number>('navBarHeightVp', 16);

    LoopLogStore.getInstance().init(this.context).then((): void => {
      this.syncSystemBarTheme();
    }).catch((err: Object): void => {
      hilog.error(DOMAIN, TAG, 'LoopLogStore init failed: %{public}s', JSON.stringify(err));
    });

    this.unsubscribeStore = LoopLogStore.getInstance().subscribe((_snap: LoopLogSnapshot): void => {
      this.syncSystemBarTheme();
    });
  }

  onDestroy(): void {
    if (this.unsubscribeStore !== undefined) {
      this.unsubscribeStore();
      this.unsubscribeStore = undefined;
    }
    this.mainWindow = undefined;
  }

  onConfigurationUpdate(newConfig: Configuration): void {
    const colorMode: number = newConfig.colorMode ?? ConfigurationConstant.ColorMode.COLOR_MODE_LIGHT;
    AppStorage.setOrCreate<number>('systemColorMode', colorMode);
    this.syncSystemBarTheme();
  }

  onWindowStageCreate(windowStage: window.WindowStage): void {
    windowStage.getMainWindow((err: Object, win: window.Window): void => {
      if (err !== undefined && err !== null) {
        hilog.error(DOMAIN, TAG, 'getMainWindow error: %{public}s', JSON.stringify(err));
        return;
      }
      this.mainWindow = win;
      win.setWindowLayoutFullScreen(true).catch((e: Object): void => {
        hilog.error(DOMAIN, TAG, 'setWindowLayoutFullScreen failed: %{public}s', JSON.stringify(e));
      });

      this.updateAvoidAreas(win);
      win.on('avoidAreaChange', (): void => {
        this.updateAvoidAreas(win);
      });
      this.syncSystemBarTheme();
    });

    windowStage.loadContent('pages/Index', (err: Object): void => {
      if (err !== undefined && err !== null) {
        hilog.error(DOMAIN, TAG, 'loadContent failed: %{public}s', JSON.stringify(err));
      }
    });
  }

  onWindowStageDestroy(): void {
    if (this.mainWindow !== undefined) {
      this.mainWindow.off('avoidAreaChange');
      this.mainWindow = undefined;
    }
  }

  private updateAvoidAreas(win: window.Window): void {
    try {
      const sysArea: window.AvoidArea = win.getWindowAvoidArea(window.AvoidAreaType.TYPE_SYSTEM);
      const navArea: window.AvoidArea = win.getWindowAvoidArea(window.AvoidAreaType.TYPE_NAVIGATION_INDICATOR);
      const topVp: number = px2vp(sysArea.topRect.height);
      const bottomVp: number = px2vp(navArea.bottomRect.height);
      AppStorage.setOrCreate<number>('statusBarHeightVp', topVp > 0 ? topVp : 0);
      AppStorage.setOrCreate<number>('navBarHeightVp', bottomVp > 0 ? bottomVp : 0);
    } catch (e) {
      hilog.warn(DOMAIN, TAG, 'updateAvoidAreas skipped: %{public}s', JSON.stringify(e));
    }
  }

  private syncSystemBarTheme(): void {
    if (this.mainWindow === undefined) {
      return;
    }
    const snap: LoopLogSnapshot = LoopLogStore.getInstance().getSnapshot();
    const sysMode: number = AppStorage.get<number>('systemColorMode') ?? ConfigurationConstant.ColorMode.COLOR_MODE_LIGHT;
    const isDark: boolean = resolveThemeIsDark(snap.settings.themeMode, sysMode);
    const props: window.SystemBarProperties = {
      statusBarColor: '#00000000',
      navigationBarColor: '#00000000',
      statusBarContentColor: isDark ? '#F6F0E8' : '#2F2925',
      navigationBarContentColor: isDark ? '#F6F0E8' : '#2F2925',
    };
    this.mainWindow.setWindowSystemBarProperties(props).catch((e: Object): void => {
      hilog.warn(DOMAIN, TAG, 'setWindowSystemBarProperties failed: %{public}s', JSON.stringify(e));
    });
  }
}
