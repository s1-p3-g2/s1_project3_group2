import { useState } from 'react';
import {
  ActivityIndicator,
  FlatList,
  Pressable,
  StyleSheet,
  Text,
  TextInput,
  View,
} from 'react-native';

export type DisplayComment = {
  id: number;
  authorId: number;
  authorName: string;
  text: string;
};

type CommentsSectionProps = {
  comments: DisplayComment[];
  isSignedIn: boolean;
  isSubmitting: boolean;
  error: string | null;
  onSubmit: (comment: string) => Promise<boolean>;
};

export function CommentsSection({
  comments,
  isSignedIn,
  isSubmitting,
  error,
  onSubmit,
}: CommentsSectionProps) {
  const [draft, setDraft] = useState('');

  async function submitComment() {
    const comment = draft.trim();
    if (!comment || isSubmitting) return;

    if (await onSubmit(comment)) {
      setDraft('');
    }
  }

  return (
    <View style={styles.section}>
      <Text style={styles.heading}>Comments</Text>

      {isSignedIn ? (
        <View style={styles.composer}>
          <TextInput
            accessibilityLabel="Write a comment"
            multiline
            maxLength={500}
            onChangeText={setDraft}
            placeholder="Share your thoughts about this duck"
            style={styles.input}
            value={draft}
          />
          <Pressable
            accessibilityRole="button"
            accessibilityState={{ disabled: !draft.trim() || isSubmitting }}
            disabled={!draft.trim() || isSubmitting}
            onPress={() => void submitComment()}
            style={[styles.submitButton, (!draft.trim() || isSubmitting) && styles.disabledButton]}
          >
            {isSubmitting ? (
              <ActivityIndicator color="#FFFFFF" />
            ) : (
              <Text style={styles.submitButtonText}>Post comment</Text>
            )}
          </Pressable>
        </View>
      ) : (
        <Text style={styles.signInMessage}>Sign in to add a comment.</Text>
      )}

      {error ? <Text accessibilityRole="alert" style={styles.error}>{error}</Text> : null}

      <FlatList
        testID="comments-list"
        data={comments}
        keyExtractor={(item) => String(item.id)}
        renderItem={({ item }) => (
          <View style={styles.comment}>
            <Text style={styles.author}>{item.authorName}</Text>
            <Text>{item.text}</Text>
          </View>
        )}
        ListEmptyComponent={<Text style={styles.empty}>No comments yet.</Text>}
      />
    </View>
  );
}

const styles = StyleSheet.create({
  section: { flex: 1, gap: 12 },
  heading: { fontSize: 20, fontWeight: 'bold' },
  composer: { gap: 8 },
  input: {
    minHeight: 72,
    maxHeight: 160,
    borderWidth: 1,
    borderColor: '#9CA3AF',
    borderRadius: 8,
    padding: 10,
    textAlignVertical: 'top',
  },
  submitButton: {
    alignSelf: 'flex-start',
    minWidth: 120,
    alignItems: 'center',
    paddingHorizontal: 16,
    paddingVertical: 10,
    borderRadius: 8,
    backgroundColor: '#1D4ED8',
  },
  disabledButton: { opacity: 0.5 },
  submitButtonText: { color: '#FFFFFF', fontWeight: '700' },
  signInMessage: { color: '#4B5563' },
  error: { color: '#B91C1C' },
  empty: { color: '#4B5563' },
  comment: { padding: 12, gap: 6, borderBottomWidth: StyleSheet.hairlineWidth },
  author: { fontWeight: 'bold' },
});
