import { useCallback, useEffect, useState } from 'react';
import {
    ActivityIndicator,
    Alert,
    KeyboardAvoidingView,
    Modal,
    Platform,
    Pressable,
    ScrollView,
    FlatList,
    Image,
    RefreshControl,
    SafeAreaView,
    StyleSheet,
    Text,
    TextInput,
    View,
} from 'react-native';

import { Colors } from '@/constants/theme';
import React from "react";
import {getAccessToken} from "@/services/auth";

// Set this to the URL where the Spring Boot backend is running.
const API_BASE_URL = process.env.EXPO_PUBLIC_API_URL ?? 'http://localhost:8080';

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
    const [showCreateModal, setShowCreateModal] = useState(false);
    const [creating, setCreating] = useState(false);
    const [duckName, setDuckName] = useState('');
    const [imageLink, setImageLink] = useState('');
    const [description, setDescription] = useState('');
    const [creatorId, setCreatorId] = useState('');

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

    const createDuck = async () => {
        if (!duckName.trim() || !imageLink.trim() || !description.trim() || !creatorId.trim()) {
            Alert.alert('Missing information', 'Please complete every field.');
            return;
        }

        const parsedCreatorId = Number(creatorId);
        if (!Number.isInteger(parsedCreatorId)) {
            Alert.alert('Invalid creator ID', 'Creator ID must be a whole number.');
            return;
        }

        setCreating(true);
        try {
            const token = getAccessToken();
            const response = await fetch(`${API_BASE_URL}/api/v1/ducks`, {
                method: 'POST',
                headers: {
                    'Content-Type': 'application/json',
                    ...(token ? {Authorization: `Bearer ${token}`} : {}),
                },
                body: JSON.stringify({
                    name: duckName.trim(),
                    image_link: imageLink.trim(),
                    description: description.trim(),
                    creator_id: parsedCreatorId,
                }),
            });

            if (!response.ok) {
                const responseBody = await response.text();
                throw new Error(responseBody || `Request failed with status ${response.status}`);
            }

            setDuckName('');
            setImageLink('');
            setDescription('');
            setCreatorId('');
            setShowCreateModal(false);
            await fetchDucks();
        } catch (requestError) {
            Alert.alert(
                'Could not create duck',
                requestError instanceof Error ? requestError.message : 'Please try again.',
            );
        } finally {
            setCreating(false);
        }
    };

    useEffect(() => {
        void fetchDucks();
    }, [fetchDucks]);

    if (loading) {
        return (
            <SafeAreaView style={styles.centered}>
                <ActivityIndicator size="large" color={Colors.light.primary} />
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
                        tintColor={Colors.light.primary}
                    />
                }
                ListHeaderComponent={
                    <View style={styles.header}>
                        <Text style={styles.title}>Duck Leaderboard</Text>
                        <Pressable
                            // accessibility stuff here for testing purposes
                            accessibilityRole="button"
                            accessibilityLabel="Create Duck"
                            style={styles.createButton}
                            onPress={() => setShowCreateModal(true)}
                        >
                            <Text style={styles.createButtonText}>+ Create Duck</Text>
                        </Pressable>
                    </View>
                }
                ListEmptyComponent={<Text style={styles.statusText}>No ducks have been rated yet.</Text>}
                renderItem={({ item, index }) => (
                    <View
                        // accessibility stuff here for testing purposes
                        accessibilityRole="article"
                        accessibilityLabel={`${item.name}, ${item.ratingScore ?? 0} points`}
                        style={styles.card}
                    >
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

            <Modal
                visible={showCreateModal}
                animationType="slide"
                transparent
                onRequestClose={() => setShowCreateModal(false)}
            >
                <KeyboardAvoidingView
                    style={styles.modalBackdrop}
                    behavior={Platform.OS === 'ios' ? 'padding' : undefined}
                >
                    <ScrollView contentContainerStyle={styles.modalScrollContent}>
                        <View style={styles.modalCard}>
                            <Text style={styles.modalTitle}>Create a Duck</Text>
                            <Text style={styles.modalSubtitle}>
                                Add the information for your new duck.
                            </Text>

                            <TextInput
                                style={styles.input}
                                placeholder="Duck name"
                                value={duckName}
                                onChangeText={setDuckName}
                                autoCapitalize="words"
                            />
                            <TextInput
                                style={styles.input}
                                placeholder="Image URL"
                                value={imageLink}
                                onChangeText={setImageLink}
                                autoCapitalize="none"
                                keyboardType="url"
                            />
                            <TextInput
                                style={[styles.input, styles.multilineInput]}
                                placeholder="Description"
                                value={description}
                                onChangeText={setDescription}
                                multiline
                                textAlignVertical="top"
                            />
                            <TextInput
                                style={styles.input}
                                placeholder="Creator ID"
                                value={creatorId}
                                onChangeText={setCreatorId}
                                keyboardType="number-pad"
                            />

                            <View style={styles.modalActions}>
                                <Pressable
                                    accessibilityRole="button"
                                    accessibilityLabel="Cancel"
                                    style={styles.cancelButton}
                                    onPress={() => setShowCreateModal(false)}
                                    disabled={creating}
                                >
                                    <Text style={styles.cancelButtonText}>Cancel</Text>
                                </Pressable>

                                <Pressable
                                    accessibilityRole="button"
                                    accessibilityLabel="Create"
                                    style={[styles.submitButton, creating && styles.disabledButton]}
                                    onPress={() => void createDuck()}
                                    disabled={creating}
                                >
                                    {creating ? (
                                        <ActivityIndicator color="#FFFFFF" />
                                    ) : (
                                        <Text style={styles.submitButtonText}>Create</Text>
                                    )}
                                </Pressable>
                            </View>
                        </View>
                    </ScrollView>
                </KeyboardAvoidingView>
            </Modal>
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
        color: Colors.light.text,
        fontSize: 28,
        fontWeight: '700',
    },
    header: {
        gap: 12,
        marginBottom: 8,
    },
    createButton: {
        alignItems: 'center',
        paddingVertical: 12,
        borderRadius: 10,
        backgroundColor: Colors.light.primary,
    },
    createButtonText: {
        color: '#FFFFFF',
        fontSize: 16,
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
        color: Colors.light.primary,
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
        color: Colors.light.primary,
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
    modalBackdrop: {
        flex: 1,
        justifyContent: 'flex-end',
        backgroundColor: 'rgba(0, 0, 0, 0.45)',
    },
    modalScrollContent: {
        flexGrow: 1,
        justifyContent: 'flex-end',
    },
    modalCard: {
        gap: 12,
        padding: 24,
        borderTopLeftRadius: 24,
        borderTopRightRadius: 24,
        backgroundColor: '#FFFFFF',
    },
    modalTitle: {
        color: Colors.light.text,
        fontSize: 24,
        fontWeight: '700',
    },
    modalSubtitle: {
        marginBottom: 4,
        color: '#6B7280',
    },
    input: {
        minHeight: 48,
        paddingHorizontal: 14,
        borderWidth: 1,
        borderColor: '#D1D5DB',
        borderRadius: 10,
        color: Colors.light.text,
        backgroundColor: '#F9FAFB',
        fontSize: 16,
    },
    multilineInput: {
        minHeight: 96,
        paddingTop: 12,
    },
    modalActions: {
        flexDirection: 'row',
        gap: 12,
        marginTop: 4,
    },
    cancelButton: {
        flex: 1,
        alignItems: 'center',
        paddingVertical: 14,
        borderRadius: 10,
        backgroundColor: '#E5E7EB',
    },
    cancelButtonText: {
        color: '#374151',
        fontSize: 16,
        fontWeight: '700',
    },
    submitButton: {
        flex: 1,
        alignItems: 'center',
        justifyContent: 'center',
        minHeight: 48,
        borderRadius: 10,
        backgroundColor: Colors.light.primary,
    },
    submitButtonText: {
        color: '#FFFFFF',
        fontSize: 16,
        fontWeight: '700',
    },
    disabledButton: {
        opacity: 0.65,
    },
});

