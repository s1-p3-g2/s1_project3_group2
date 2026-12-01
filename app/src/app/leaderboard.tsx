import { useCallback, useEffect, useState } from 'react';
import {
    ActivityIndicator,
    FlatList,
    Image,
    RefreshControl,
    SafeAreaView,
    StyleSheet,
    Text,
    View,
} from 'react-native';

import { Colors } from '@/constants/theme';

// Set this to the URL where the Spring Boot backend is running.
const API_BASE_URL = 'http://localhost:8080';

type Duck = {
    duckId: number;
    name: string;
    imageLink: string | null;
    description: string | null;
    ratingScore: number | null;
};

export default function LeaderboardScreen() {
    const [ducks, setDucks] = useState<Duck[]>([]);
    const [loading, setLoading] = useState(true);
    const [refreshing, setRefreshing] = useState(false);
    const [error, setError] = useState<string | null>(null);

    const fetchDucks = useCallback(async (isRefresh = false) => {
        if (isRefresh) {
            setRefreshing(true);
        } else {
            setLoading(true);
        }
        setError(null);

        try {
            const response = await fetch(`${API_BASE_URL}/api/v1/ducks/allRanked`);

            if (!response.ok) {
                throw new Error(`Request failed with status ${response.status}`);
            }

            const data = (await response.json()) as Duck[];
            setDucks(data);
        } catch (requestError) {
            setError(
                requestError instanceof Error
                    ? requestError.message
                    : 'Unable to load the leaderboard.',
            );
        }

        setLoading(false);
        setRefreshing(false);
    }, []);

    useEffect(() => {
        void fetchDucks();
    }, [fetchDucks]);

    if (loading) {
        return (
            <SafeAreaView style={styles.centered}>
                <ActivityIndicator size="large" color={Colors.light.tint} />
                <Text style={styles.statusText}>Loading leaderboard...</Text>
            </SafeAreaView>
        );
    }

    if (error && ducks.length === 0) {
        return (
            <SafeAreaView style={styles.centered}>
                <Text style={styles.errorText}>Could not load the leaderboard.</Text>
                <Text style={styles.statusText}>{error}</Text>
            </SafeAreaView>
        );
    }

    return (
        <SafeAreaView style={styles.container}>
            <FlatList
                data={ducks}
                keyExtractor={(duck) => String(duck.duckId)}
                contentContainerStyle={ducks.length === 0 ? styles.emptyContent : styles.listContent}
                refreshControl={
                    <RefreshControl
                        refreshing={refreshing}
                        onRefresh={() => void fetchDucks(true)}
                        tintColor={Colors.light}
                    />
                }
                ListHeaderComponent={<Text style={styles.title}>Duck Leaderboard</Text>}
                ListEmptyComponent={<Text style={styles.statusText}>No ducks have been rated yet.</Text>}
                renderItem={({ item, index }) => (
                    <View style={styles.card}>
                        <Text style={styles.rank}>#{index + 1}</Text>
                        {item.imageLink ? (
                            <Image source={{ uri: item.imageLink }} style={styles.image} />
                        ) : (
                            <View style={[styles.image, styles.imagePlaceholder]}>
                                <Text style={styles.placeholderText}>🦆</Text>
                            </View>
                        )}
                        <View style={styles.details}>
                            <Text style={styles.name} numberOfLines={1}>{item.name}</Text>
                            <Text style={styles.description}>
                                {item.description || 'No description provided.'}
                            </Text>
                            <Text style={styles.score}>{item.ratingScore ?? 0} points</Text>
                        </View>
                    </View>
                )}
            />
        </SafeAreaView>
    );
}

const styles = StyleSheet.create({
    container: {
        flex: 1,
        backgroundColor: Colors.light.background,
    },
    centered: {
        flex: 1,
        alignItems: 'center',
        justifyContent: 'center',
        padding: 24,
        backgroundColor: Colors.light.background,
    },
    listContent: {
        padding: 20,
        gap: 12,
    },
    emptyContent: {
        flexGrow: 1,
        alignItems: 'center',
        justifyContent: 'center',
        padding: 20,
    },
    title: {
        marginBottom: 8,
        color: Colors.light.text,
        fontSize: 28,
        fontWeight: '700',
    },
    card: {
        flexDirection: 'row',
        alignItems: 'center',
        gap: 12,
        padding: 12,
        borderRadius: 16,
        backgroundColor: '#FFFFFF',
        elevation: 2,
        shadowColor: '#000',
        shadowOpacity: 0.08,
        shadowRadius: 6,
        shadowOffset: { width: 0, height: 2 },
    },
    rank: {
        width: 30,
        color: Colors.light,
        fontSize: 18,
        fontWeight: '700',
        textAlign: 'center',
    },
    image: {
        width: 76,
        height: 76,
        borderRadius: 12,
        backgroundColor: '#E5E7EB',
    },
    imagePlaceholder: {
        alignItems: 'center',
        justifyContent: 'center',
    },
    placeholderText: {
        fontSize: 34,
    },
    details: {
        flex: 1,
        gap: 4,
    },
    name: {
        color: Colors.light.text,
        fontSize: 19,
        fontWeight: '700',
    },
    description: {
        color: '#4B5563',
        fontSize: 14,
    },
    score: {
        color: Colors.light,
        fontSize: 13,
        fontWeight: '600',
    },
    statusText: {
        marginTop: 8,
        color: '#6B7280',
        textAlign: 'center',
    },
    errorText: {
        color: '#B91C1C',
        fontSize: 17,
        fontWeight: '700',
        textAlign: 'center',
    },
});
