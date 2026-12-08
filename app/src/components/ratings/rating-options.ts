import {useEffect, useState} from 'react';
import {
  getRatingDucks,
  getRatingUsers,
  RatingDuckOption,
  RatingUserOption,
} from '@/services/ratings-api';

export function useRatingOptions(includeUsers = false) {
  const [ducks, setDucks] = useState<RatingDuckOption[]>([]);
  const [users, setUsers] = useState<RatingUserOption[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string>();

  useEffect(() => {
    let active = true;
    setLoading(true);
    setError(undefined);

    const userRequest = includeUsers ? getRatingUsers() : Promise.resolve<RatingUserOption[]>([]);
    Promise.all([getRatingDucks(), userRequest])
      .then(([loadedDucks, loadedUsers]) => {
        if (!active) return;
        setDucks(loadedDucks);
        setUsers(loadedUsers);
      })
      .catch((reason) => {
        if (!active) return;
        setError(reason instanceof Error ? reason.message : 'Could not load rating options.');
      })
      .finally(() => {
        if (active) setLoading(false);
      });

    return () => {
      active = false;
    };
  }, [includeUsers]);

  return {ducks, users, loading, error};
}

export function duckOptionLabel(duck: RatingDuckOption) {
  return `Duck #${duck.duckId} — ${duck.name || 'Unnamed duck'}`;
}

export function userOptionLabel(user: RatingUserOption) {
  return `${user.username || 'Unnamed user'} (#${user.userId})`;
}

export function duckOptionsFor(
  ducks: RatingDuckOption[],
  ratedDuckIds: number[],
  filter: 'all' | 'rated' | 'unrated',
) {
  const rated = new Set(ratedDuckIds);
  const toOption = (duck: RatingDuckOption) => ({
    label: duckOptionLabel(duck),
    value: duck.duckId,
  });

  return ducks
    .filter((duck) => filter === 'all' || (filter === 'rated' ? rated.has(duck.duckId) : !rated.has(duck.duckId)))
    .map(toOption);
}
