import {RatingResponse, RankingResponse} from '@/services/ratings-api';
import {RatingsText, RatingsView, ratingsColors, ratingsStyles} from './ratings-theme';

export function RatingResponseCard({rating, title = 'Rating response'}: {
  rating: RatingResponse;
  title?: string;
}) {
  return (
    <RatingsView style={ratingsStyles.response}>
      <RatingsText style={ratingsStyles.responseLabel}>{title}</RatingsText>
      <RatingsText style={ratingsStyles.responseValue}>Duck #{rating.duckId}</RatingsText>
      <RatingsText style={rating.isPositive ? ratingsStyles.positive : ratingsStyles.negative}>
        {rating.isPositive ? 'Positive rating' : 'Negative rating'}
      </RatingsText>
      <RatingsText themeColor="textSecondary">User #{rating.userId}</RatingsText>
    </RatingsView>
  );
}

export function RankingResponseCard({ranking}: {ranking: RankingResponse}) {
  return (
    <RatingsView style={ratingsStyles.response}>
      <RatingsText style={ratingsStyles.responseLabel}>Ranking response</RatingsText>
      <RatingsText style={ratingsStyles.responseValue}>Duck #{ranking.duckId}</RatingsText>
      <RatingsText>Score: {ranking.score}</RatingsText>
      <RatingsText style={{color: ratingsColors.accent}}>Position: #{ranking.position}</RatingsText>
    </RatingsView>
  );
}
