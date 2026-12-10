import {
  deleteMyRating,
  getMyRatings,
  getRating,
  getRatingByUser,
  getRatings,
  postMyRating,
} from '../src/services/ratings-api';
import {setAccessToken} from '../src/services/auth';

type FetchMock = jest.SpiedFunction<typeof fetch>;

function response(body: unknown, status = 200) {
  return {
    ok: status >= 200 && status < 300,
    status,
    text: async () => JSON.stringify(body),
  } as Response;
}

function problemResponse(detail: string, status: number) {
  return response({
    type: 'urn:ratemyduck:problem:rating-not-found',
    title: 'Not Found',
    status,
    detail,
  }, status);
}

describe('ratings API client', () => {
  let fetchMock: FetchMock;

  beforeEach(() => {
    fetchMock = jest
        .spyOn(globalThis, 'fetch')
        .mockRejectedValue(new Error('Unexpected fetch request'));
    setAccessToken('test-token');
  });

  afterEach(() => {
    setAccessToken(null);
    fetchMock.mockRestore();
  });
  test('sends the bearer token and unwraps a paginated admin response', async () => {
    fetchMock.mockResolvedValue(response({
      content: [{userId: 4, duckId: 9, isPositive: true}],
      totalElements: 1,
    }));

    await expect(getRatings()).resolves.toEqual([
      {userId: 4, duckId: 9, isPositive: true},
    ]);

    const [, init] = fetchMock.mock.calls[0] as [string, RequestInit];
    expect(init.headers).toBeInstanceOf(Headers);
    expect((init.headers as Headers).get('Authorization')).toBe('Bearer test-token');
  });

  test('uses the user ratings route for ratings by user', async () => {
    fetchMock.mockResolvedValue(response({content: []}));

    await getRatingByUser(12);

    expect(fetchMock.mock.calls[0][0]).toBe('http://localhost:8080/api/v1/ratings/users/12');
  });

  test('returns a single object from the single-rating route', async () => {
    const rating = {userId: 4, duckId: 9, isPositive: false};
    fetchMock.mockResolvedValue(response(rating));

    await expect(getRating(9, 4)).resolves.toEqual(rating);
    expect(fetchMock.mock.calls[0][0]).toBe(
      'http://localhost:8080/api/v1/ratings/ducks/9/users/4',
    );
  });

  test('sends the authenticated create payload as a boolean', async () => {
    fetchMock.mockResolvedValue(response({userId: 4, duckId: 9, isPositive: true}, 201));

    await postMyRating(9, true);

    const [url, init] = fetchMock.mock.calls[0] as [string, RequestInit];
    expect(url).toBe('http://localhost:8080/api/v1/ratings/me/9');
    expect(init.method).toBe('POST');
    expect(init.body).toBe('true');
  });

  test('uses the authenticated delete route', async () => {
    fetchMock.mockResolvedValue(response(null, 204));

    await expect(deleteMyRating(9)).resolves.toBeUndefined();
    expect(fetchMock.mock.calls[0][0]).toBe('http://localhost:8080/api/v1/ratings/me/9');
    expect((fetchMock.mock.calls[0][1] as RequestInit).method).toBe('DELETE');
  });

  test('turns unauthorized responses into a sign-in error', async () => {
    fetchMock.mockResolvedValue(response({message: 'Unauthorized'}, 401));

    await expect(getMyRatings()).rejects.toThrow(
      'You must sign in before using ratings.',
    );
  });

  test('uses RFC 9457 detail for rating errors', async () => {
    fetchMock.mockResolvedValue(problemResponse('Requested rating does not exist', 404));

    await expect(getMyRatings()).rejects.toThrow('Requested rating does not exist');

    const [, init] = fetchMock.mock.calls[0] as [string, RequestInit];
    expect((init.headers as Headers).get('Accept')).toContain('application/problem+json');
  });
});
import {afterEach, beforeEach, describe, expect, jest, test} from '@jest/globals';

