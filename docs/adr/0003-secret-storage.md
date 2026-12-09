ADR-<0003>: <secret storage>


Status: <Accepted> Date: <2026-12-08> Deciders: <names > Supersedes: <"none"> Related PR(s): no pr made due to it being a secret

Context
What problem forced a decision, and what constraints applied at the time? Name the forces: requirements from the guide, free-tier limits, deadlines, what the team already knows.

<We needed for our secrets to not be exposed, not be a pain to pass around, simple, and obviously we needed them to not be free for everyone to see>

Options considered

Option	Pros	Cons

<untracked files: quick and easy | since the changes are untracked and not held by a third party handling the secrets when 4 people are altering them can be difficult>		

<Github Actions Secrets: less hassle, wider scope, more established | more annoying to set up>				


Decision

<We will go with the simpler untracked files since that's easier to implement, especially since we haven't been too concerned about security before so this is new. Additionally project requirements like dependabot are built around keeping in house secrets secrets, not third party ones so we will make better use of the various security features we have to implement>

Consequences
What becomes easier, what becomes harder, and what the team now has to live with or revisit.

Good: < Easy to setup, meshes well with project requirments >

Bad: < Hard to maintain, but it's only for 4-5 weeks>

Follow-up: <no issue was done semi organically, requires security.md>
