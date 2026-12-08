import {Modal, Pressable, ScrollView, StyleSheet, View} from 'react-native';
import {useState} from 'react';
import {RatingsText, ratingsColors, ratingsStyles} from './ratings-theme';

export type RatingSelectOption = {
  label: string;
  value: number;
};

export type RatingSelectGroup = {
  label: string;
  options: RatingSelectOption[];
};

type RatingSelectProps = {
  label: string;
  placeholder: string;
  accessibilityLabel?: string;
  options?: RatingSelectOption[];
  groups?: RatingSelectGroup[];
  value?: number;
  onChange: (value: number) => void;
  loading?: boolean;
  error?: string;
};

export function RatingSelect({
  label,
  placeholder,
  accessibilityLabel,
  options = [],
  groups,
  value,
  onChange,
  loading = false,
  error,
}: RatingSelectProps) {
  const [open, setOpen] = useState(false);
  const selectableOptions = groups?.flatMap((group) => group.options) ?? options;
  const selected = selectableOptions.find((option) => option.value === value);
  const disabled = loading || selectableOptions.length === 0;
  const menuTitle = accessibilityLabel ?? label;

  return (
    <View style={styles.field}>
      <RatingsText>{label}</RatingsText>
      <Pressable
        accessibilityRole="button"
        accessibilityLabel={accessibilityLabel ?? label}
        disabled={disabled}
        onPress={() => setOpen(true)}
        style={[ratingsStyles.input, styles.trigger, disabled && styles.disabled]}
      >
        <RatingsText themeColor={selected ? undefined : 'textSecondary'}>
          {loading ? 'Loading options…' : selected?.label ?? (selectableOptions.length ? placeholder : 'No options available')}
        </RatingsText>
      </Pressable>
      {error && <RatingsText style={ratingsStyles.error}>Error loading options: {error}</RatingsText>}

      <Modal visible={open} transparent animationType="fade" onRequestClose={() => setOpen(false)}>
        <Pressable style={styles.overlay} onPress={() => setOpen(false)}>
          <Pressable
            accessibilityRole="dialog"
            accessibilityLabel={accessibilityLabel ? `${accessibilityLabel} options` : `${label} options`}
            testID={accessibilityLabel ? `${accessibilityLabel}-menu` : undefined}
            style={styles.menu}
            onPress={(event) => event.stopPropagation()}
          >
            <RatingsText type="subtitle">{menuTitle}</RatingsText>
            <ScrollView contentContainerStyle={styles.options}>
              {(groups ?? [{label: '', options}]).map((group) => (
                <View key={group.label || 'options'} style={styles.group}>
                  {group.label && <RatingsText style={styles.groupLabel}>{group.label}</RatingsText>}
                  {group.options.map((option) => (
                    <Pressable
                      key={option.value}
                      accessibilityRole="button"
                      accessibilityLabel={option.label}
                      testID={`rating-option-${option.value}`}
                      onPress={() => {
                        onChange(option.value);
                        setOpen(false);
                      }}
                      style={[styles.option, option.value === value && styles.selectedOption]}
                    >
                      <RatingsText>{option.label}</RatingsText>
                    </Pressable>
                  ))}
                </View>
              ))}
            </ScrollView>
          </Pressable>
        </Pressable>
      </Modal>
    </View>
  );
}

const styles = StyleSheet.create({
  field: {width: '100%', gap: 8},
  trigger: {justifyContent: 'center'},
  disabled: {opacity: 0.6},
  overlay: {
    flex: 1,
    justifyContent: 'center',
    padding: 24,
    backgroundColor: 'rgba(0, 0, 0, 0.45)',
  },
  menu: {
    width: '100%',
    maxWidth: 560,
    maxHeight: '80%',
    alignSelf: 'center',
    padding: 18,
    borderRadius: 16,
    borderWidth: 1,
    borderColor: ratingsColors.border,
    backgroundColor: ratingsColors.surface,
    gap: 12,
  },
  options: {gap: 8},
  group: {gap: 8},
  groupLabel: {
    marginTop: 4,
    color: ratingsColors.muted,
    fontSize: 13,
    fontWeight: '700',
    textTransform: 'uppercase',
    letterSpacing: 0.6,
  },
  option: {
    minHeight: 44,
    justifyContent: 'center',
    paddingHorizontal: 12,
    borderRadius: 9,
    borderWidth: 1,
    borderColor: ratingsColors.border,
    backgroundColor: ratingsColors.input,
  },
  selectedOption: {backgroundColor: ratingsColors.surfaceRaised},
});
