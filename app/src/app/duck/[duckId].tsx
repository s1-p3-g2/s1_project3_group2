import { useEffect, useState } from 'react';
import { ActivityIndicator, StyleSheet, Text, View } from 'react-native';
import { useLocalSearchParams } from 'expo-router';

import { CommentsSection } from '@/components/ui/comments-section';
import { DuckProfile } from '@/components/ui/duck-profile';
import { getAccessToken } from '@/services/auth';
import { API_URL } from '@/services/service-constants';

type Duck = {
  duckId: number;
  name: string;
  imageLink: string | null;
  description: string | null;
  creatorId: number;
  ratingScore: number;
};

type DuckRanking = {
  duckId: number;
  score: number;
  position: number;
};

type ApiComment = {
  comment_id: number;
  user_id: number;
  duck_id: number;
  comment: string;
};

type DisplayComment = {
  id: number;
  authorId: number;
  authorName: string;
  text: string;
  createdAt: string;
};

async function fetchJson<T>(path: string, signal: AbortSignal): Promise<T> {
  const token = getAccessToken();
  const response = await fetch(`${API_URL}${path}`, {
    signal,
    headers: token ? { Authorization: `Bearer ${token}` } : undefined,
  });

  if (!response.ok) {
    throw new Error(`Request failed (${response.status}) for ${path}`);
  }

  return (await response.json()) as T;
}

export default function DuckDetailsScreen() {
  const { duckId: duckIdParam } = useLocalSearchParams<{ duckId: string }>();
  const duckId = Number(duckIdParam);

  const [duck, setDuck] = useState<Duck | null>(null);
  const [position, setPosition] = useState(0);
  const [comments, setComments] = useState<DisplayComment[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    if (!Number.isInteger(duckId) || duckId <= 0) {
      setError('Invalid duck ID.');
      setLoading(false);
      return;
    }

    const controller = new AbortController();

    async function loadScreen() {
      setLoading(true);
      setError(null);

      try {
        const [duckData, ranking, apiComments] = await Promise.all([
          fetchJson<Duck>(`/api/v1/ducks/${duckId}`, controller.signal),
          fetchJson<DuckRanking>(`/api/v1/ratings/rank/${duckId}`, controller.signal),
          fetchJson<ApiComment[]>(`/api/ducks/${duckId}/comments`, controller.signal),
        ]);

        if (controller.signal.aborted) return;

        setDuck(duckData);
        setPosition(ranking.position);
        setComments(
          apiComments.map((comment) => ({
            id: comment.comment_id,
            authorId: comment.user_id,
            authorName: `User #${comment.user_id}`,
            text: comment.comment,
            // The comments API currently does not return a creation date.
            createdAt: '',
          })),
        );
      } catch (requestError) {
        if (!controller.signal.aborted) {
          setError(
            requestError instanceof Error
              ? requestError.message
              : 'Could not load this duck.',
          );
        }
      } finally {
        if (!controller.signal.aborted) {
          setLoading(false);
        }
      }
    }

    void loadScreen();

    return () => controller.abort();
  }, [duckId]);

  if (loading) {
    return (
      <View style={styles.centered}>
        <ActivityIndicator />
        <Text>Loading duck…</Text>
      </View>
    );
  }

  if (error || !duck) {
    return (
      <View style={styles.centered}>
        <Text>{error ?? 'Duck not found.'}</Text>
      </View>
    );
  }

  return (
    <View style={styles.screen}>
      <DuckProfile
        name={duck.name}
        imageLink={duck.imageLink ?? ''}
        description={duck.description ?? 'No description available.'}
        ratingScore={duck.ratingScore}
        creatorId={duck.creatorId}
        position={position}
      />

      <View style={styles.comments}>
        <CommentsSection comments={comments} />
      </View>
    </View>
  );
}

const styles = StyleSheet.create({
  screen: {
    flex: 1,
    padding: 16,
    gap: 16,
  },
  comments: {
    flex: 1,
  },
  centered: {
    flex: 1,
    alignItems: 'center',
    justifyContent: 'center',
    gap: 12,
    padding: 24,
  },
});