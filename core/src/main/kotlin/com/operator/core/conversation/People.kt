package com.operator.core.conversation

/**
 * What people call each other, to tell "Dana, can you pass the salt?" from a question for Operator.
 *
 * Common given names in the United States. Left out are those that are also an ordinary word, a month or a town ("Will it rain",
 * "May", "Austin, then?"): dropping the user's question is worse than answering one meant for Mark. Nothing here is kept or learned.
 */
internal object People {
    private const val CALLED = "mom mommy mum dad daddy grandma grandpa honey sweetie babe guys folks siri alexa cortana bixby"
    private const val GIVEN = """
        aaron abby abigail adam adrian aiden alan albert alex alexander alexis alice alicia allison amanda amber amy andrea andrew andy angela anita ann anna anne annie
        anthony antonio ashley barbara barry becky ben benjamin bethany betty beverly bob bobby brad bradley brandon brenda brendan brent brett brian brittany bruce bryan
        caleb cameron carl carla carlos carol caroline carolyn carrie casey catherine cathy chad charles charlie cheryl chloe chris christian christina christine christopher
        cindy claire cody colin connor courtney craig cynthia dale dan dana daniel danielle danny darren dave david deborah debbie debra denise dennis derek diana diane
        don donald donna doris dorothy doug douglas dustin dylan ed eddie edward eileen elaine eleanor elizabeth ellen emily emma eric erica erik erin ethan eugene evan
        evelyn frances fred gabriel gary george gerald gina gloria greg gregory hannah harold harry heather heidi helen henry holly howard ian isaac isabella jack jacob
        jacqueline jake james jamie jan jane janet janice jared jason jay jean jeff jeffrey jen jenna jennifer jenny jeremy jerry jesse jessica jill jim jimmy joan joanna
        joe joel john johnny jon jonathan jose joseph josh joshua joyce juan judy julia julie justin karen karl kate katherine kathleen kathy katie kayla keith kelly ken
        kenneth kevin kim kimberly kristen kristin kyle larry laura lauren leah leo leon leslie liam linda lisa logan lori louis lucas lucy luis luke lynn maggie marcus
        margaret maria marie marilyn martha martin matt matthew megan melanie melissa mia michael michelle miguel mike molly monica nancy naomi natalie nate nathan
        nicholas nick nicole noah nora oliver olivia pam pamela patricia patrick paul paula peggy peter phil philip phillip phyllis rachel ralph randy ray raymond rebecca
        renee rhonda ricardo richard rick ricky rita robert roberto robin rodney roger ron ronald roy russell ruth ryan sally sam samantha samuel sandra sandy sara sarah
        scott sean seth shane shannon sharon shawn sheila shirley sophia sophie stacy stanley stephanie stephen steve steven stuart susan suzanne sylvia tammy tara taylor
        ted teresa terry theresa thomas tiffany tim timothy tina todd tom tommy toni tony tracy travis trevor tyler valerie vanessa veronica vicki vincent walter wanda
        wayne wendy william yolanda yvonne zach zachary zoe"""
    val NAMES: Set<String> = "$CALLED $GIVEN".split(Regex("""\s+""")).filterTo(HashSet()) { it.isNotEmpty() }
}
