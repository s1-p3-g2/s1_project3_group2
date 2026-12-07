package org.example.backend.users;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.server.ResponseStatusException;

/**
 * Tests user provisioning and database-backed administrator permissions.
 *
 * @author Victoria Ha
 * @version 0.2.0
 * @since 12/3/2026
 */
class UserServiceTest {

    private UserRepository repository;
    private UserService service;

    @BeforeEach
    void setUp() {
        repository = mock(UserRepository.class);
        service = new UserService(repository);
    }

    // ---------- Finding users ----------

    @Test
    void findUserReturnsMatchingUser() {
        User user = mock(User.class);
        when(repository.findById(1L)).thenReturn(Optional.of(user));

        User result = service.findUser(1L);

        assertSame(user, result);
    }

    @Test
    void findUserThrowsNotFoundWhenUserDoesNotExist() {
        when(repository.findById(1L)).thenReturn(Optional.empty());

        ResponseStatusException error = assertThrows(
            ResponseStatusException.class,
            () -> service.findUser(1L)
        );

        assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());
    }

    // ---------- Checking admin status ----------

    @Test
    void isAdminReturnsFalseWhenUserDoesNotExist() {
        when(repository.findById(1L)).thenReturn(Optional.empty());

        assertFalse(service.isAdmin(1L));
    }

    @Test
    void isAdminReturnsFalseForRegularUser() {
        User user = mock(User.class);
        when(repository.findById(1L)).thenReturn(Optional.of(user));
        when(user.isAdmin()).thenReturn(false);

        assertFalse(service.isAdmin(1L));
    }

    @Test
    void isAdminReturnsTrueForAdministrator() {
        User user = mock(User.class);
        when(repository.findById(1L)).thenReturn(Optional.of(user));
        when(user.isAdmin()).thenReturn(true);

        assertTrue(service.isAdmin(1L));
    }

    // ---------- Listing users ----------

    @Test
    void getUsersRejectsAnonymousCaller() {
        ResponseStatusException error = assertThrows(
            ResponseStatusException.class,
            () -> service.getUsers(null)
        );

        assertEquals(HttpStatus.UNAUTHORIZED, error.getStatusCode());
        verifyNoInteractions(repository);
    }

    @Test
    void getUsersRejectsUnauthenticatedJwtToken() {
        JwtAuthenticationToken authentication = signedInAuthentication();
        authentication.setAuthenticated(false);

        ResponseStatusException error = assertThrows(
            ResponseStatusException.class,
            () -> service.getUsers(authentication)
        );

        assertEquals(HttpStatus.UNAUTHORIZED, error.getStatusCode());
        verifyNoInteractions(repository);
    }

    @Test
    void getUsersRejectsSignedInUserWithoutDatabaseRecord() {
        when(repository.findById(1L)).thenReturn(Optional.empty());

        ResponseStatusException error = assertThrows(
            ResponseStatusException.class,
            () -> service.getUsers(signedInAuthentication())
        );

        assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());
        verify(repository, never()).findAll();
    }

    @Test
    void getUsersRejectsRegularUser() {
        mockSignedInUser(false);

        ResponseStatusException error = assertThrows(
            ResponseStatusException.class,
            () -> service.getUsers(signedInAuthentication())
        );

        assertEquals(HttpStatus.FORBIDDEN, error.getStatusCode());
        verify(repository, never()).findAll();
    }

    @Test
    void getUsersReturnsProfilesForAdministrator() {
        mockSignedInUser(true);

        User listedUser = mock(User.class);
        when(listedUser.getUserId()).thenReturn(2L);
        when(listedUser.getUsername()).thenReturn("Duck owner");
        when(listedUser.getBio()).thenReturn("I like ducks");
        when(listedUser.getProfilePic())
            .thenReturn("https://example.com/duck.png");
        when(listedUser.isAdmin()).thenReturn(false);
        when(listedUser.getEmail()).thenReturn("duck@example.com");

        when(repository.findAll()).thenReturn(List.of(listedUser));

        List<UserService.UserResponse> result =
            service.getUsers(signedInAuthentication());

        assertEquals(
            List.of(new UserService.UserResponse(
                2L,
                "Duck owner",
                "I like ducks",
                "https://example.com/duck.png",
                false,
                "duck@example.com"
            )),
            result
        );
    }

    @Test
    void getUsersChecksCurrentDatabaseAdminStatusOnEveryCall() {
        User signedInUser = mockSignedInUser(true);
        when(repository.findAll()).thenReturn(List.of(signedInUser));

        service.getUsers(signedInAuthentication());

        // The same JWT must not retain revoked administrator access.
        when(signedInUser.isAdmin()).thenReturn(false);

        ResponseStatusException error = assertThrows(
            ResponseStatusException.class,
            () -> service.getUsers(signedInAuthentication())
        );

        assertEquals(HttpStatus.FORBIDDEN, error.getStatusCode());
        verify(repository, times(2)).findById(1L);
        verify(repository, times(1)).findAll();
    }

    // ---------- Changing admin status ----------

    @Test
    void changeAdminStatusRejectsAnonymousCaller() {
        ResponseStatusException error = assertThrows(
            ResponseStatusException.class,
            () -> service.changeAdminStatus(null, 2L, true)
        );

        assertEquals(HttpStatus.UNAUTHORIZED, error.getStatusCode());
        verifyNoInteractions(repository);
    }

    @Test
    void changeAdminStatusRejectsRegularUser() {
        mockSignedInUser(false);

        ResponseStatusException error = assertThrows(
            ResponseStatusException.class,
            () -> service.changeAdminStatus(
                signedInAuthentication(), 2L, true
            )
        );

        assertEquals(HttpStatus.FORBIDDEN, error.getStatusCode());

        // Looking up the caller is required; looking up the target is forbidden.
        verify(repository).findById(1L);
        verify(repository, never()).findById(2L);
        verify(repository, never()).save(any(User.class));
    }

    @Test
    void changeAdminStatusPreventsRegularUserFromPromotingThemself() {
        User signedInUser = mockSignedInUser(false);

        ResponseStatusException error = assertThrows(
            ResponseStatusException.class,
            () -> service.changeAdminStatus(
                signedInAuthentication(), 1L, true
            )
        );

        assertEquals(HttpStatus.FORBIDDEN, error.getStatusCode());
        verify(signedInUser, never()).setAdmin(anyBoolean());
        verify(repository, never()).save(any(User.class));
    }

    @Test
    void changeAdminStatusThrowsNotFoundForMissingTarget() {
        mockSignedInUser(true);
        when(repository.findById(99L)).thenReturn(Optional.empty());

        ResponseStatusException error = assertThrows(
            ResponseStatusException.class,
            () -> service.changeAdminStatus(
                signedInAuthentication(), 99L, true
            )
        );

        assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());
        verify(repository, never()).save(any(User.class));
    }

    @Test
    void changeAdminStatusAllowsAdministratorToPromoteUser() {
        mockSignedInUser(true);

        User targetUser = mock(User.class);
        when(targetUser.getEmail()).thenReturn("quackmaster@example.test");
        when(repository.findById(2L)).thenReturn(Optional.of(targetUser));

        service.changeAdminStatus(signedInAuthentication(), 2L, true);

        verify(targetUser).setAdmin(true);
        verify(repository).save(targetUser);
    }

    @Test
    void changeAdminStatusAllowsAdministratorToDemoteUser() {
        mockSignedInUser(true);

        User targetUser = mock(User.class);
        when(targetUser.getEmail()).thenReturn("quackmaster@example.test");
        when(repository.findById(2L)).thenReturn(Optional.of(targetUser));

        service.changeAdminStatus(signedInAuthentication(), 2L, false);

        verify(targetUser).setAdmin(false);
        verify(repository).save(targetUser);
    }

    @Test
    void changeAdminStatusRejectsPromotionWithoutStoredEmail() {
        mockSignedInUser(true);

        User targetUser = mock(User.class);
        when(targetUser.getEmail()).thenReturn(null);
        when(repository.findById(2L)).thenReturn(Optional.of(targetUser));

        ResponseStatusException error = assertThrows(
            ResponseStatusException.class,
            () -> service.changeAdminStatus(
                signedInAuthentication(), 2L, true
            )
        );

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        verify(targetUser, never()).setAdmin(anyBoolean());
        verify(repository, never()).save(any(User.class));
    }

    @Test
    void changeAdminStatusRejectsDemotionWithBlankStoredEmail() {
        mockSignedInUser(true);

        User targetUser = mock(User.class);
        when(targetUser.getEmail()).thenReturn("   ");
        when(repository.findById(2L)).thenReturn(Optional.of(targetUser));

        ResponseStatusException error = assertThrows(
            ResponseStatusException.class,
            () -> service.changeAdminStatus(
                signedInAuthentication(), 2L, false
            )
        );

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        verify(targetUser, never()).setAdmin(anyBoolean());
        verify(repository, never()).save(any(User.class));
    }
    // ---------- Updating profiles ----------

    @Test
    void updateProfileAllowsRegularSignedInUser() {
        User signedInUser = mockSignedInUser(false);

        service.updateProfile(
            signedInAuthentication(),
            "New Duck Name",
            "I love ducks.",
            "https://example.com/profile.png"
        );

        verify(signedInUser).setUsername("New Duck Name");
        verify(signedInUser).setBio("I love ducks.");
        verify(signedInUser).setProfilePic(
            "https://example.com/profile.png"
        );
        verify(repository).save(signedInUser);
    }

    @Test
    void updateProfileTrimsEditableFields() {
        User signedInUser = mockSignedInUser(false);

        service.updateProfile(
            signedInAuthentication(),
            "  New Duck Name  ",
            "  I love ducks.  ",
            "  https://example.com/profile.png  "
        );

        verify(signedInUser).setUsername("New Duck Name");
        verify(signedInUser).setBio("I love ducks.");
        verify(signedInUser).setProfilePic(
            "https://example.com/profile.png"
        );
        verify(repository).save(signedInUser);
    }

    @Test
    void updateProfileAllowsBlankBioAndPhotoUrlToClearThoseFields() {
        User signedInUser = mockSignedInUser(false);

        service.updateProfile(
            signedInAuthentication(),
            "New Duck Name",
            "   ",
            "   "
        );

        verify(signedInUser).setUsername("New Duck Name");
        verify(signedInUser).setBio(null);
        verify(signedInUser).setProfilePic(null);
        verify(repository).save(signedInUser);
    }

    @Test
    void updateProfileRejectsBlankDisplayName() {
        ResponseStatusException error = assertThrows(
            ResponseStatusException.class,
            () -> service.updateProfile(
                signedInAuthentication(),
                "   ",
                "I love ducks.",
                null
            )
        );

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        verifyNoInteractions(repository);
    }

    @Test
    void updateProfileRejectsDisplayNameOver100Characters() {
        String tooLongName = "a".repeat(101);

        ResponseStatusException error = assertThrows(
            ResponseStatusException.class,
            () -> service.updateProfile(
                signedInAuthentication(),
                tooLongName,
                null,
                null
            )
        );

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        verifyNoInteractions(repository);
    }

    @Test
    void updateProfileRejectsBioOver250Characters() {
        String tooLongBio = "a".repeat(251);

        ResponseStatusException error = assertThrows(
            ResponseStatusException.class,
            () -> service.updateProfile(
                signedInAuthentication(),
                "Duck Name",
                tooLongBio,
                null
            )
        );

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        verifyNoInteractions(repository);
    }

    @Test
    void updateProfileRejectsNonHttpsPhotoUrl() {
        ResponseStatusException error = assertThrows(
            ResponseStatusException.class,
            () -> service.updateProfile(
                signedInAuthentication(),
                "Duck Name",
                null,
                "http://example.com/profile.png"
            )
        );

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        verifyNoInteractions(repository);
    }

    @Test
    void updateProfileRejectsMalformedPhotoUrl() {
        ResponseStatusException error = assertThrows(
            ResponseStatusException.class,
            () -> service.updateProfile(
                signedInAuthentication(),
                "Duck Name",
                null,
                "not-a-url"
            )
        );

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        verifyNoInteractions(repository);
    }

    @Test
    void updateProfileRejectsAnonymousCaller() {
        ResponseStatusException error = assertThrows(
            ResponseStatusException.class,
            () -> service.updateProfile(
                null,
                "New Duck Name",
                "I love ducks.",
                "https://example.com/profile.png"
            )
        );

        assertEquals(HttpStatus.UNAUTHORIZED, error.getStatusCode());
        verifyNoInteractions(repository);
    }

    // ---------- Creating users after provider verification ----------

    @Test
    void findOrCreateUserSavesNewNonAdminUser() {
        when(repository.findByProviderAndAuthSub("google", "456"))
            .thenReturn(Optional.empty());

        when(repository.existsByEmailIgnoreCaseAndProviderNot(
            "duck@example.com", "google"
        )).thenReturn(false);

        when(repository.save(any(User.class)))
            .thenAnswer(invocation -> invocation.getArgument(0));

        User result = service.findOrCreateUser(
            "google",
            "456",
            "Duck Friend",
            "https://example.com/google-picture.png",
            "duck@example.com"
        );

        assertEquals("google", result.getProvider());
        assertEquals("456", result.getAuthSub());
        assertEquals("Duck Friend", result.getUsername());
        assertEquals(
            "https://example.com/google-picture.png",
            result.getProfilePic()
        );
        assertEquals("duck@example.com", result.getEmail());
        assertNull(result.getBio());
        assertFalse(result.isAdmin());

        verify(repository).existsByEmailIgnoreCaseAndProviderNot(
            "duck@example.com", "google"
        );
        verify(repository).save(result);
    }

    @Test
    void findOrCreateUserPreservesExistingUser() {
        User existingUser = new User(
            "My chosen username",
            "github",
            "123",
            "My custom bio",
            "https://example.com/custom-picture.png",
            "duck@example.com"
        );
        existingUser.setAdmin(true);

        when(repository.existsByEmailIgnoreCaseAndProviderNot(
            "duck@example.com", "github"
        )).thenReturn(false);

        when(repository.findByProviderAndAuthSub("github", "123"))
            .thenReturn(Optional.of(existingUser));

        User result = service.findOrCreateUser(
            "github",
            "123",
            "Different provider username",
            "https://example.com/new-provider-picture.png",
            "duck@example.com"
        );

        assertSame(existingUser, result);
        assertEquals("My chosen username", result.getUsername());
        assertEquals("My custom bio", result.getBio());
        assertEquals(
            "https://example.com/custom-picture.png",
            result.getProfilePic()
        );
        assertEquals("duck@example.com", result.getEmail());
        assertTrue(result.isAdmin());

        verify(repository).existsByEmailIgnoreCaseAndProviderNot(
            "duck@example.com", "github"
        );
        verify(repository, never()).save(any(User.class));
    }

    @Test
    void findOrCreateUserSeparatesProvidersWithTheSameId() {
        User githubUser = new User(
            "GitHub Duck",
            "github",
            "123",
            null,
            null,
            "github-duck@example.com"
        );

        when(repository.findByProviderAndAuthSub("github", "123"))
            .thenReturn(Optional.of(githubUser));
        when(repository.findByProviderAndAuthSub("google", "123"))
            .thenReturn(Optional.empty());

        when(repository.existsByEmailIgnoreCaseAndProviderNot(
            "github-duck@example.com", "github"
        )).thenReturn(false);
        when(repository.existsByEmailIgnoreCaseAndProviderNot(
            "google-duck@example.com", "google"
        )).thenReturn(false);

        when(repository.save(any(User.class)))
            .thenAnswer(invocation -> invocation.getArgument(0));

        User githubResult = service.findOrCreateUser(
            "github", "123", "GitHub Duck", null,
            "github-duck@example.com"
        );
        User googleResult = service.findOrCreateUser(
            "google", "123", "Google Duck", null,
            "google-duck@example.com"
        );

        assertSame(githubUser, githubResult);
        assertNotSame(githubResult, googleResult);
        assertEquals("google", googleResult.getProvider());
        assertEquals("123", googleResult.getAuthSub());
        assertEquals("Google Duck", googleResult.getUsername());
        assertEquals("google-duck@example.com", googleResult.getEmail());
        assertFalse(googleResult.isAdmin());

        verify(repository, times(1)).save(any(User.class));
        verify(repository).save(googleResult);
    }

    @Test
    void findOrCreateUserRejectsGoogleWhenEmailBelongsToGithub() {
        when(repository.existsByEmailIgnoreCaseAndProviderNot(
            "duck@example.com", "google"
        )).thenReturn(true);

        ResponseStatusException error = assertThrows(
            ResponseStatusException.class,
            () -> service.findOrCreateUser(
                "google", "456", "Google Duck", null,
                "duck@example.com"
            )
        );

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        verify(repository, never()).save(any(User.class));
    }

    @Test
    void findOrCreateUserRejectsGithubWhenEmailBelongsToGoogle() {
        when(repository.existsByEmailIgnoreCaseAndProviderNot(
            "duck@example.com", "github"
        )).thenReturn(true);

        ResponseStatusException error = assertThrows(
            ResponseStatusException.class,
            () -> service.findOrCreateUser(
                "github", "123", "GitHub Duck", null,
                "duck@example.com"
            )
        );

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        verify(repository, never()).save(any(User.class));
    }

    @Test
    void findOrCreateUserRejectsConflictEvenForExistingAccount() {
        User existingUser = new User(
            "Google Duck",
            "google",
            "456",
            null,
            null,
            "duck@example.com"
        );

        when(repository.findByProviderAndAuthSub("google", "456"))
            .thenReturn(Optional.of(existingUser));
        when(repository.existsByEmailIgnoreCaseAndProviderNot(
            "duck@example.com", "google"
        )).thenReturn(true);

        ResponseStatusException error = assertThrows(
            ResponseStatusException.class,
            () -> service.findOrCreateUser(
                "google", "456", "Google Duck", null,
                "duck@example.com"
            )
        );

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        verify(repository, never()).save(any(User.class));
    }

    @Test
    void findOrCreateUserTrimsEmailBeforeCheckingAndSaving() {
        when(repository.findByProviderAndAuthSub("google", "456"))
            .thenReturn(Optional.empty());
        when(repository.save(any(User.class)))
            .thenAnswer(invocation -> invocation.getArgument(0));

        User result = service.findOrCreateUser(
            "google", "456", "Duck Friend", null,
            "  duck@example.com  "
        );

        assertEquals("duck@example.com", result.getEmail());
        verify(repository).existsByEmailIgnoreCaseAndProviderNot(
            "duck@example.com", "google"
        );
        verify(repository).save(result);
    }

    @Test
    void findOrCreateUserRejectsMissingEmail() {
        ResponseStatusException error = assertThrows(
            ResponseStatusException.class,
            () -> service.findOrCreateUser(
                "google", "456", "Duck Friend", null, null
            )
        );

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        verifyNoInteractions(repository);
    }

    @Test
    void findOrCreateUserRejectsBlankEmail() {
        ResponseStatusException error = assertThrows(
            ResponseStatusException.class,
            () -> service.findOrCreateUser(
                "google", "456", "Duck Friend", null, "   "
            )
        );

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        verifyNoInteractions(repository);
    }

    // ---------- Shared test setup ----------

    /**
     * Makes the repository return the caller identified by JWT subject "1".
     */
    private User mockSignedInUser(boolean admin) {
        User user = mock(User.class);
        when(user.isAdmin()).thenReturn(admin);
        when(repository.findById(1L)).thenReturn(Optional.of(user));

        return user;
    }

    /**
     * Creates an authenticated JWT identity for service unit tests.
     * Token signature validation is tested separately in security tests.
     */
    private JwtAuthenticationToken signedInAuthentication() {
        Jwt jwt = Jwt.withTokenValue("unit-test-token")
            .header("alg", "HS256")
            .subject("1")
            .build();

        return new JwtAuthenticationToken(jwt, List.of());
    }
}