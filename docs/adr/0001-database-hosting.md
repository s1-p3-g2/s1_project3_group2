ADR-<0001>: <database hosting>

Status: <Accepted > Date: <2026-12-7> Deciders: <names (@Alyosha-ctrl, @Vha4493, @Paullert, @BillyP2002)> Supersedes:"none"> Related PR(s): <https://github.com/s1-p3-g2/s1_project3_group2/pull/38>

Context
We obviously needed somewhere to store our stuff on the internet, not much of a realized thing if it can only be accessed on our computers. We needed something that we all roughly knew, that could be easily worked with through java, and was common enough to have support.

Options considered

Option	Pros	Cons

<Supabase: well known to us, teachers, and peers | fairly static due to the structure since it's not a more flexible noSQL database>		

<Neon: autoscales, AI assistant, pgAdmin integration | not as well known >		

<Firebase: scales well, established | expensive>		


Decision


<We will choose supabase, since for us scaling isn't all that neccessary. The fact that practically everyone in the class is using Supabase means that we can get help from a wide variety of people, and have more resources to learn and implement our work.>

Consequences

Good: <It becomes easier to ask for help>

Bad: <it becomes harder to scale to large extremes>

Follow-up: <Once implemented we will be essentially locked in due to the difficulties of migration, issues opened, tests or docs this requires>
