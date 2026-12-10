import {getAccessToken} from '@/services/auth';
import {API_URL} from "@/services/service-constants";

export type RatingResponse = {
  userId: number;
  duckId: number;
  isPositive: boolean;
};

export type RankingResponse = {
  duckId: number;
  score: number;
  position: number;
};

export type RatingUserOption = {
  userId: number;
  username: string;
  email: string;
};

export type RatingDuckOption = {
  duckId: number;
  name: string;
};

type RatingPage = {
  content: RatingResponse[];
  totalElements?: number;
  totalPages?: number;
  number?: number;
  size?: number;
};

async function request<T>(path: string, init: RequestInit = {}): Promise<T> {
  const token = getAccessToken();
  const headers = new Headers(init.headers);
  headers.set('Accept', 'application/json, application/problem+json');
  if (init.body && !headers.has('Content-Type')) {
    headers.set('Content-Type', 'application/json');
  }
  if (token) {
    headers.set('Authorization', `Bearer ${token}`);
  }

  const response = await fetch(`${API_URL}${path}`, {...init, headers});
  const text = await response.text();
  let body: unknown = null;
  if (text) {
    try {
      body = JSON.parse(text);
    } catch {
      body = text;
    }
  }

  if (!response.ok) {
    const problem = body as ProblemDetails | null;
    const message = typeof problem === 'object' && problem !== null && 'detail' in problem
      ? String(problem.detail)
      : typeof problem === 'object' && problem !== null && 'message' in problem
        ? String(problem.message)
      : `Request failed: ${response.status}`;
    throw new Error(response.status === 401
      ? 'You must sign in before using ratings.'
      : message);
  }

  return body as T;
}

function pageContent(body: RatingPage | RatingResponse[]) {
  return Array.isArray(body) ? body : body.content ?? [];
}

export async function getRatings(): Promise<RatingResponse[]> {
  return pageContent(await request<RatingPage | RatingResponse[]>('/api/v1/ratings'));
}

export async function postRating(userId: number, duckId: number, ratingChoice: boolean): Promise<RatingResponse> {
  return request<RatingResponse>('/api/v1/ratings', {
    method: 'POST',
    body: JSON.stringify({userId, duckId, isPositive: ratingChoice}),
  });
}

export async function putRating(userId: number, duckId: number, ratingChoice: boolean): Promise<RatingResponse> {
  return request<RatingResponse>('/api/v1/ratings', {
    method: 'PUT',
    body: JSON.stringify({userId, duckId, isPositive: ratingChoice}),
  });
}

export async function getRatingByDuck(duckId: number): Promise<RatingResponse[]> {
  return pageContent(await request<RatingPage | RatingResponse[]>(`/api/v1/ratings/ducks/${duckId}`));
}

export async function getRatingByUser(userId: number): Promise<RatingResponse[]> {
  return pageContent(await request<RatingPage | RatingResponse[]>(`/api/v1/ratings/users/${userId}`));
}

export async function getRating(duckId: number, userId: number): Promise<RatingResponse> {
  return request<RatingResponse>(`/api/v1/ratings/ducks/${duckId}/users/${userId}`);
}

export async function getDuckRanking(duckId: number): Promise<RankingResponse> {
  return request<RankingResponse>(`/api/v1/ratings/rank/${duckId}`);
}

let ratingUsersRequest: Promise<RatingUserOption[]> | undefined;
let ratingDucksRequest: Promise<RatingDuckOption[]> | undefined;

export function getRatingUsers(): Promise<RatingUserOption[]> {
  if (!ratingUsersRequest) {
    ratingUsersRequest = request<RatingUserOption[]>('/api/users').catch((error) => {
      ratingUsersRequest = undefined;
      throw error;
    });
  }
  return ratingUsersRequest;
}

export function getRatingDucks(): Promise<RatingDuckOption[]> {
  if (!ratingDucksRequest) {
    ratingDucksRequest = request<RatingDuckOption[]>('/api/v1/ducks/allRanked').catch((error) => {
      ratingDucksRequest = undefined;
      throw error;
    });
  }
  return ratingDucksRequest;
}

export async function deleteRating(userId: number, duckId: number): Promise<void> {
  await request<void>(`/api/v1/ratings/ducks/${duckId}/users/${userId}`, {method: 'DELETE'});
}

export async function getMyRatings(pageSize?: number): Promise<RatingResponse[]> {
  const query = pageSize ? `?size=${pageSize}` : '';
  return pageContent(await request<RatingPage | RatingResponse[]>(`/api/v1/ratings/me${query}`));
}

export async function getMyRating(duckId: number): Promise<RatingResponse> {
  return request<RatingResponse>(`/api/v1/ratings/me/${duckId}`);
}

export async function postMyRating(duckId: number, isPositive: boolean): Promise<RatingResponse> {
  return request<RatingResponse>(`/api/v1/ratings/me/${duckId}`, {
    method: 'POST',
    body: JSON.stringify(isPositive),
  });
}

export async function putMyRating(duckId: number, isPositive: boolean): Promise<RatingResponse> {
  return request<RatingResponse>(`/api/v1/ratings/me/${duckId}`, {
    method: 'PUT',
    body: JSON.stringify(isPositive),
  });
}

export async function deleteMyRating(duckId: number): Promise<void> {
  await request<void>(`/api/v1/ratings/me/${duckId}`, {method: 'DELETE'});
}
