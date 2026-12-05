/**
 * Below are the colors that are used in the app. The colors are defined in the light and dark mode.
 * There are many other ways to style your app. For example, [Nativewind](https://www.nativewind.dev/),
 * [Tamagui](https://tamagui.dev/), [unistyles](https://unistyl.es/), etc.
 */

import '@/global.css';

import { Platform } from 'react-native';

export const Colors = {
  light: {
    text: '#17324D',
    background: '#EAF6FF',
    backgroundElement: '#FFFFFF',
    backgroundSelected: '#D5EAF8',
    textSecondary: '#465D73',
    border: '#C7D8E6',
    primary: '#17324D',
    accent: '#FFD54F',
    githubBackground: '#24292F',
    githubText: '#FFFFFF',
    googleText: '#17324D',
  },
  dark: {
    text: '#EAF6FF',
    background: '#102030',
    backgroundElement: '#1B3044',
    backgroundSelected: '#29455F',
    textSecondary: '#B3C7D9',
    border: '#405A70',
    primary: '#B8DEFF',
    accent: '#FFD54F',
    githubBackground: '#24292F',
    githubText: '#FFFFFF',
    googleText: '#EAF6FF',
  },
} as const;

export type ThemeColor = keyof typeof Colors.light & keyof typeof Colors.dark;

export const Fonts = Platform.select({
  ios: {
    /** iOS `UIFontDescriptorSystemDesignDefault` */
    sans: 'system-ui',
    /** iOS `UIFontDescriptorSystemDesignSerif` */
    serif: 'ui-serif',
    /** iOS `UIFontDescriptorSystemDesignRounded` */
    rounded: 'ui-rounded',
    /** iOS `UIFontDescriptorSystemDesignMonospaced` */
    mono: 'ui-monospace',
  },
  default: {
    sans: 'normal',
    serif: 'serif',
    rounded: 'normal',
    mono: 'monospace',
  },
  web: {
    sans: 'var(--font-display)',
    serif: 'var(--font-serif)',
    rounded: 'var(--font-rounded)',
    mono: 'var(--font-mono)',
  },
});

export const Spacing = {
  half: 2,
  one: 4,
  two: 8,
  three: 16,
  four: 24,
  five: 32,
  six: 64,
} as const;

export const BottomTabInset = Platform.select({ ios: 50, android: 80 }) ?? 0;
export const MaxContentWidth = 800;