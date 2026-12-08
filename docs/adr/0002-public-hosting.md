ADR-<0002>: <public hosting>
Back to the Project 03 guide

Status: <Accepted> Date: <2026-12-08> Deciders: <names (@github)> Supersedes: <"none"> Related PR(s): <links to the code PR(s) that implement this decision>

Context
What problem forced a decision, and what constraints applied at the time? Name the forces: requirements from the guide, free-tier limits, deadlines, what the team already knows.

<We needed to allow people to publicly touch our api, and our frontend website. We needed it to be cheap, quick since we started late, and be advanced enough for us to port over all our work>

Options considered
Option	Pros	Cons
<Render: Well known, easy to deploy | slow to start>		
<option Github Pages: Common, uses same structure as our other work | free tier too small>		

Decision
One or two sentences, stated plainly: "We will ..."

<We will use Render since the process was explained earlier to us in lessons, its free tier is expansive enough, and will allow us to host our site and our api on the same service. Additionally it's one of the quicker ones to set up with you essentially just chucking your github and keys at it, then making sure the github isn't bad.>

Consequences
What becomes easier, what becomes harder, and what the team now has to live with or revisit.

Good: <Easier to deploy>
Bad: <Slower to start up>
Follow-up: <issues opened, tests or docs this requires>