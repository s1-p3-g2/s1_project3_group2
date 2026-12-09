What We Changed
Hosted the api and frontend
bugfixed issues with the login
documentation updates
playwright testing
correct api error formatting
style, pmd, and spotbugs code cleanup
ui updates

What we Could've Done Better
We should've done the ADR's a while ago, while making them personally I discovered that our method of choosing our secret keeping was well wrong. It should've been superseded which both would have helped us points wise and saved us a pile of pain caused by poor early decision making. 
In general documentation was a last minute concern if any for us when it was supposed to be frontloaded.
Better communication inbetween classes we only had one or two outside meetings when they would have really helped
Difficulty with making connective tissue, comments and ratings connections to leaderboard would have been much better if established earlier, clearly gotten down, and a bit more blended together.
Improper testing, we made tests usually last, which did help but obviously weren't as useful as ones that held us to a premade contract. Additionally it led to improper tests molded to the current state even if that state was wrong causing tests to fail extremely easily since they depend on a house of cards. 
Reviewing too quick, oftentimes reviews were done quickly, only giving a cursory scan for if the tests failed instead of looking for structural issues, leading to merging bad code and having to make a bug fix PR instead of requesting changes ahead of time which is a lot better for pretty much everyone involved.