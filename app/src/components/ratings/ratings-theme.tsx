import {StyleSheet, View, type ViewProps} from 'react-native';
import {ThemedText, type ThemedTextProps} from '@/components/themed-text';
import {Colors, Spacing} from "@/constants/theme";

export const ratingsColors = {
  page: Colors.light.background,
  surface: Colors.light.backgroundElement,
  surfaceRaised: Colors.light.backgroundSelected,
  input: Colors.light.backgroundElement,
  border: Colors.light.border,
  text: Colors.light.text,
  muted: Colors.light.textSecondary,
  positive: '#166534',
  negative: '#991B1B',
  accent: Colors.light.accent,
  error: '#991B1B',
  primary: Colors.light.primary,
} as const;

export const ratingsStyles = StyleSheet.create({
  scroll: {
    flex: 1,
    backgroundColor: ratingsColors.page,
  },
  screen: {
    flexGrow: 1,
    width: '100%',
    alignItems: 'center',
    padding: 20,
    paddingBottom: 104,
    gap: 18,
    backgroundColor: ratingsColors.page,
  },
  content: {
    width: '100%',
    maxWidth: 1120,
    gap: 18,
  },
  heading: {
    gap: 8,
    paddingVertical: 8,
  },
  grid: {
    width: '100%',
    flexDirection: 'row',
    flexWrap: 'wrap',
    justifyContent: 'center',
    alignItems: 'flex-start',
    gap: 16,
  },
  section: {
    width: '100%',
    padding: 18,
    borderRadius: 16,
    borderWidth: 1,
    borderColor: ratingsColors.border,
    backgroundColor: ratingsColors.surface,
    gap: 12,
  },
  card: {
    flexGrow: 1,
    flexBasis: 360,
    maxWidth: 548,
    minHeight: 250,
    padding: 18,
    borderRadius: 16,
    borderWidth: 1,
    borderColor: ratingsColors.border,
    backgroundColor: ratingsColors.surface,
    gap: 12,
  },
  module: {
    width: '100%',
    gap: 14,
  },
  input: {
    minHeight: 44,
    paddingHorizontal: 12,
    borderRadius: 9,
    borderWidth: 1,
    borderColor: ratingsColors.border,
    backgroundColor: ratingsColors.input,
    color: ratingsColors.text,
  },
  response: {
    width: '100%',
    padding: 14,
    borderRadius: 12,
    borderWidth: 1,
    borderColor: ratingsColors.border,
    backgroundColor: ratingsColors.surfaceRaised,
    gap: 5,
  },
  responseLabel: {
    color: ratingsColors.muted,
    fontSize: 13,
    fontWeight: '700',
    textTransform: 'uppercase',
    letterSpacing: 0.6,
  },
  responseValue: {
    color: ratingsColors.text,
    fontSize: 17,
    fontWeight: '600',
  },
  positive: {color: ratingsColors.positive},
  negative: {color: ratingsColors.negative},
  error: {color: ratingsColors.error},
  list: {width: '100%', gap: 8},
  listViewport: {
    width: '100%',
    maxHeight: 280,
    flexGrow: 0,
    borderRadius: 10,
  },
  button: {
    minHeight: 44,
    alignItems: 'center',
    justifyContent: 'center',
    paddingHorizontal: Spacing.three,
    borderRadius: 8,
    backgroundColor: ratingsColors.primary,
  },
  buttonText: {
    color: '#FFFFFF',
    fontWeight: '700',
  },
});

export function RatingsView({style, ...props}: ViewProps) {
  return <View {...props} style={[ratingsStyles.module, style]} />;
}

export function RatingsText(props: ThemedTextProps) {
  const color = props.themeColor === 'textSecondary' ? ratingsColors.muted : ratingsColors.text;
  return <ThemedText {...props} style={[{color}, props.style]} />;
}

