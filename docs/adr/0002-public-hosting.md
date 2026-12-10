ADR-<0002>: <public hosting>

Status: <Accepted> Date: <2026-12-08> Deciders: <names (@Alyosha-ctrl, @Vha4493, @Paullert, @BillyP2002)> Supersedes: <"none"> Related PR(s): <https://github.com/s1-p3-g2/s1_project3_group2/pull/106>

Context

What problem forced a decision, and what constraints applied at the time? Name the forces: requirements from the guide, free-tier limits, deadlines, what the team already knows.

<We needed to allow people to publicly touch our api, and our frontend website. We needed it to be cheap, quick since we started late, and be advanced enough for us to port over all our work>

Options considered

Option	Pros	Cons

<Render: Well known, easy to deploy | slow to start>		

<Github Pages: Common, uses same structure as our other work | free tier too small>		

Decision

<We will use Render since the process was explained earlier to us in lessons, its free tier is expansive enough, and will allow us to host our site and our api on the same service. Additionally it's one of the quicker ones to set up with you essentially just chucking your github and keys at it, then making sure the github isn't bad.>

Consequences
What becomes easier, what becomes harder, and what the team now has to live with or revisit.

Good: Easier to deploy

Bad: Slower to start up

Follow-up: opened https://github.com/s1-p3-g2/s1_project3_group2/issues/96, needs to be tested manually and with playwright
