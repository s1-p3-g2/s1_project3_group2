import { useEffect, useState } from 'react';
import { ActivityIndicator, StyleSheet, Text, View } from 'react-native';
import { useLocalSearchParams } from 'expo-router';

import { CommentsSection, type DisplayComment } from '@/components/ui/comments-section';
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

async function fetchJson<T>(path: string, signal: AbortSignal): Promise<T> {
  const response = await fetch(`${API_URL}${path}`, {
    signal,
  });

  if (!response.ok) {
    throw new Error(`Request failed (${response.status}) for ${path}`);
  }

  return (await response.json()) as T;
}

async function fetchRanking(
  duckId: number,
  signal: AbortSignal,
): Promise<DuckRanking | null> {
  const path = `/api/v1/ratings/rank/${duckId}`;
  const response = await fetch(`${API_URL}${path}`, { signal });

  // Ducks without any ratings are not included in the ranking query.
  if (response.status === 404) return null;
  if (!response.ok) {
    throw new Error(`Request failed (${response.status}) for ${path}`);
  }

  return (await response.json()) as DuckRanking;
}

export default function DuckDetailsScreen() {
  const { duckId: duckIdParam } = useLocalSearchParams<{ duckId: string }>();
  const duckId = Number(duckIdParam);

  const [duck, setDuck] = useState<Duck | null>(null);
  const [position, setPosition] = useState<number | null>(null);
  const [comments, setComments] = useState<DisplayComment[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [commentError, setCommentError] = useState<string | null>(null);
  const [submittingComment, setSubmittingComment] = useState(false);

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
          fetchRanking(duckId, controller.signal),
          fetchJson<ApiComment[]>(`/api/ducks/${duckId}/comments`, controller.signal),
        ]);

        if (controller.signal.aborted) return;

        setDuck(duckData);
        setPosition(ranking?.position ?? null);
        setComments(
          apiComments.map((comment) => ({
            id: comment.comment_id,
            authorId: comment.user_id,
            authorName: `User #${comment.user_id}`,
            text: comment.comment,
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

  async function addComment(text: string): Promise<boolean> {
    const token = getAccessToken();
    if (!token) {
      setCommentError('Sign in to add a comment.');
      return false;
    }

    setSubmittingComment(true);
    setCommentError(null);
    try {
      const response = await fetch(`${API_URL}/api/ducks/${duckId}/comments`, {
        method: 'POST',
        headers: {
          Authorization: `Bearer ${token}`,
          'Content-Type': 'application/json',
        },
        body: JSON.stringify({ comment: text }),
      });

      if (!response.ok) {
        const problem = await response.json().catch(() => null) as { detail?: string } | null;
        throw new Error(problem?.detail ?? `Could not post comment (${response.status}).`);
      }

      const savedComment = await response.json() as ApiComment;
      setComments((current) => [
        ...current,
        {
          id: savedComment.comment_id,
          authorId: savedComment.user_id,
          authorName: `User #${savedComment.user_id}`,
          text: savedComment.comment,
        },
      ]);
      return true;
    } catch (requestError) {
      setCommentError(
        requestError instanceof Error ? requestError.message : 'Could not post comment.',
      );
      return false;
    } finally {
      setSubmittingComment(false);
    }
  }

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
        <CommentsSection
          comments={comments}
          error={commentError}
          isSignedIn={Boolean(getAccessToken())}
          isSubmitting={submittingComment}
          onSubmit={addComment}
        />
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
