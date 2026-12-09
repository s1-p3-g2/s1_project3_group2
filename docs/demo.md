Alrighty this is Rate My Duck!

In order to take a look at our fine delights you should go here https://rate-my-duck-frontend.onrender.com

The api it connects to is here https://rate-my-duck-api.onrender.com/

Vertical Slice Walk Through
First in order to do this open the website in a private tab without cookies

Then login via github or google

Exit start it back up again and attempt to login with the same email but different providers.

At this point you should be told no.

exit again and log back in with an admin account

Look at the settings, alter a detail, see that it was changed

Go to the ratings, make a rating, see the rating, update the rating, then delete the rating

Then as the admin view all the ratings and delete someone elses rating and then view all the ratings again

Then Go to the leaderboard

See all the ducks, then press create, make a duck with a name, image_link, and a description

Then look at the ducks again to find your duck

Then click on a duck to see the comments section 

post a comment then see a comment

Dry Run Scenario Cards

1. Show what a user who does not own a resource sees when they request it.
   They should see a 403 forbidden error
2. Roll back production to the previous release, then forward again.
   Click revert to on the previous release, then to put it back forward click revert to the latest release
3. Show the health endpoint and the log line for the request you just made.
   use the public render api to put in the health end point
4. Revoke a user's admin role and show the 403.
   Go into the supabase make them no longer an admin and then try to alter someone else's stuff
5. A secret has leaked: walk through rotating it using your runbook.
    
6. The database is unreachable: show what the user sees and what your runbook says to do.
    If the database is unreachable the user sees only the login, and the empty ratings page which will ask them to log in, the leaderboard will say failed to fetch

Planned Vs Shipped

Login/OATH/Admin: Shipped in the intended state

Leaderboard: Able to post, and view the duck as desired in the PRD a duck, but unable to edit a duck

Comments: Unknown since it is currently unfinished, but what's in there right now is just the backend and improperly tested backend

Rating: Done within its slice, but not completely connected to the leaderboard with ratings not changing rating_score
