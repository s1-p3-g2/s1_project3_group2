import { afterEach, beforeEach, describe, expect, jest, test } from '@jest/globals';
import { fireEvent, render, screen } from '@testing-library/react-native';

import ManageAdminsScreen from '../src/app/admin';
import { setAccessToken } from '../src/services/auth';

jest.mock('expo-router', () => ({
    router: {
        canGoBack: jest.fn(),
        back: jest.fn(),
        replace: jest.fn(),
    },
    useFocusEffect: (effect: () => void | (() => void)) => {
        const { useEffect } = jest.requireActual<typeof import('react')>('react');
        useEffect(effect, [effect]);
    },
}));

const API_BASE_URL = process.env.EXPO_PUBLIC_API_URL ?? 'http://localhost:8080';

function response(status: number, body?: unknown): Response {
    return {
        ok: status >= 200 && status < 300,
        status,
        json: async () => body,
    } as Response;
}

describe('Manage admins screen', () => {
    let fetchMock: jest.SpiedFunction<typeof fetch>;

    beforeEach(() => {
        setAccessToken('test-token');
        fetchMock = jest
            .spyOn(globalThis, 'fetch')
            .mockRejectedValue(new Error('Unexpected fetch request'));
    });

    afterEach(() => {
        setAccessToken(null);
        jest.restoreAllMocks();
    });

    function mockUserList(isAdmin: boolean) {
        fetchMock
            .mockResolvedValueOnce(response(200, {
                authenticated: true,
                userId: 1,
                isAdmin: true,
            }))
            .mockResolvedValueOnce(response(200, [{
                userId: 2,
                username: 'Quackmaster',
                isAdmin,
                email: 'quackmaster@example.test',
            }]));
    }

    describe.each([
        {
            action: 'Promote',
            startingIsAdmin: false,
            startingRole: 'Member',
            nextRole: 'Admin',
            nextAction: 'Demote',
        },
        {
            action: 'Demote',
            startingIsAdmin: true,
            startingRole: 'Admin',
            nextRole: 'Member',
            nextAction: 'Promote',
        },
    ])('$action Quackmaster', ({
                                   action,
                                   startingIsAdmin,
                                   startingRole,
                                   nextRole,
                                   nextAction,
                               }) => {
        test('sends the requested role and updates the row after success', async () => {
            mockUserList(startingIsAdmin);
            fetchMock.mockResolvedValueOnce(response(204));

            await render(<ManageAdminsScreen />);

            const button = await screen.findByRole('button', {
                name: `${action} Quackmaster`,
            });
            expect(screen.getByText(startingRole)).toBeDefined();

            await fireEvent.press(button);

            expect(fetchMock).toHaveBeenLastCalledWith(
                `${API_BASE_URL}/api/users/2/admin`,
                expect.objectContaining({
                    method: 'PATCH',
                    headers: expect.objectContaining({
                        Authorization: 'Bearer test-token',
                        'Content-Type': 'application/json',
                    }),
                    body: JSON.stringify({ isAdmin: !startingIsAdmin }),
                })
            );

            await screen.findByRole('button', {
                name: `${nextAction} Quackmaster`,
            });
            expect(screen.getByText(nextRole)).toBeDefined();
        });

        test('keeps the original role when the server rejects the change', async () => {
            mockUserList(startingIsAdmin);
            fetchMock.mockResolvedValueOnce(response(409));

            await render(<ManageAdminsScreen />);

            const button = await screen.findByRole('button', {
                name: `${action} Quackmaster`,
            });
            await fireEvent.press(button);

            await screen.findByText('Could not update this user. Please try again.');
            expect(screen.getByText(startingRole)).toBeDefined();
            expect(screen.getByRole('button', {
                name: `${action} Quackmaster`,
            })).toBeDefined();
        });
    });
});