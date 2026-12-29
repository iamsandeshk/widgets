package com.widgetzy.catalog

/** Things to read. The quotes are out of copyright; everything else was written for this app. */
object Words {
    data class Quote(val text: String, val by: String)

    data class Word(val word: String, val kind: String, val meaning: String)

    val QUOTES = listOf(
        Quote("We know what we are, but know not what we may be.", "William Shakespeare"),
        Quote("Though she be but little, she is fierce.", "William Shakespeare"),
        Quote("There is nothing either good or bad, but thinking makes it so.", "William Shakespeare"),
        Quote("Nothing great was ever achieved without enthusiasm.", "Ralph Waldo Emerson"),
        Quote("Hitch your wagon to a star.", "Ralph Waldo Emerson"),
        Quote("Our life is frittered away by detail. Simplify, simplify.", "Henry David Thoreau"),
        Quote("There is no charm equal to tenderness of heart.", "Jane Austen"),
        Quote("I declare after all there is no enjoyment like reading!", "Jane Austen"),
        Quote("Forever is composed of nows.", "Emily Dickinson"),
        Quote("Hope is the thing with feathers that perches in the soul.", "Emily Dickinson"),
        Quote("We are all in the gutter, but some of us are looking at the stars.", "Oscar Wilde"),
        Quote("I can resist everything except temptation.", "Oscar Wilde"),
        Quote("I am large, I contain multitudes.", "Walt Whitman"),
        Quote("A thing of beauty is a joy for ever.", "John Keats"),
        Quote("To strive, to seek, to find, and not to yield.", "Alfred Tennyson"),
        Quote("Lost time is never found again.", "Benjamin Franklin"),
        Quote("Well done is better than well said.", "Benjamin Franklin"),
        Quote("It's no use going back to yesterday, because I was a different person then.", "Lewis Carroll"),
        Quote("I am no bird; and no net ensnares me.", "Charlotte Brontë"),
        Quote("I am not afraid of storms, for I am learning how to sail my ship.", "Louisa May Alcott"),
        Quote("What is now proved was once only imagined.", "William Blake"),
        Quote("No bird soars too high, if he soars with his own wings.", "William Blake"),
        Quote("Beware; for I am fearless, and therefore powerful.", "Mary Shelley"),
        Quote("I am the master of my fate, I am the captain of my soul.", "William Ernest Henley"),
    )

    val WORDS = listOf(
        Word("Petrichor", "noun", "the smell of rain on dry ground"),
        Word("Halcyon", "adjective", "calm and golden, like a remembered summer"),
        Word("Ephemeral", "adjective", "lasting only a short while"),
        Word("Sonder", "noun", "knowing that every stranger has a life as full as yours"),
        Word("Limerence", "noun", "the giddy state of being in love"),
        Word("Susurrus", "noun", "a soft whispering or rustling sound"),
        Word("Gossamer", "noun", "something light, thin and delicate"),
        Word("Serendipity", "noun", "finding good things without looking for them"),
        Word("Mellifluous", "adjective", "smooth and sweet to hear"),
        Word("Apricity", "noun", "the warmth of the sun in winter"),
        Word("Quiddity", "noun", "what makes a thing itself and nothing else"),
        Word("Lagniappe", "noun", "a small extra gift given with a purchase"),
        Word("Numinous", "adjective", "filling you with awe"),
        Word("Defenestrate", "verb", "to throw someone or something out of a window"),
        Word("Crepuscular", "adjective", "active or happening at twilight"),
        Word("Eunoia", "noun", "beautiful thinking; goodwill towards others"),
        Word("Tintinnabulation", "noun", "the ringing of bells"),
        Word("Perspicacious", "adjective", "quick to notice and understand"),
        Word("Nadir", "noun", "the lowest point of something"),
        Word("Zenith", "noun", "the highest point, straight overhead"),
        Word("Ineffable", "adjective", "too great to be put into words"),
        Word("Collywobbles", "noun", "a nervous, fluttery stomach"),
        Word("Verdant", "adjective", "green with growing plants"),
        Word("Sillage", "noun", "the trail of scent someone leaves behind"),
        Word("Bumbershoot", "noun", "an old playful word for an umbrella"),
        Word("Equanimity", "noun", "staying calm when things get hard"),
        Word("Somnolent", "adjective", "sleepy, or making you so"),
        Word("Penumbra", "noun", "the soft outer edge of a shadow"),
    )

    val FACTS = listOf(
        "An octopus has three hearts and blue blood.", "Honey can stay good to eat for many years when sealed.",
        "Venus takes longer to turn once than to go round the sun.", "Bananas are berries, but strawberries are not.",
        "A day on Mars is about 40 minutes longer than ours.", "Wombats leave droppings shaped like cubes.",
        "Scotland's national animal is the unicorn.", "Light from the sun takes about eight minutes to reach us.",
        "Sharks were around before trees were.", "The heart of a blue whale weighs about as much as a motorbike.",
        "Water can boil and freeze at the same time.", "Sea otters hold hands to keep from drifting apart.",
        "Lightning is hotter than the surface of the sun.", "The Eiffel Tower grows by some centimetres in summer heat.",
        "A group of flamingos is called a flamboyance.", "Your nose can tell apart a vast number of smells.",
        "Cleopatra lived closer to the Moon landing than to the building of the Great Pyramid.", "Oxford University is older than the Aztec Empire.",
        "There are more ways to shuffle a pack of cards than atoms on Earth.", "Koalas have fingerprints much like ours.",
        "Saturn would float in water, if you found a bath big enough.", "Butterflies taste with their feet.",
        "The dot over an i is called a tittle.", "Hummingbirds can fly backwards.",
    )

    val KIND = listOf(
        "Start small. Start now.", "You have done harder things.", "Rest counts too.", "One thing at a time.", "Good enough is good.", "Ask for help early.",
        "Drink it while it's hot.", "Be where your feet are.", "Say it kindly.", "Slow is smooth.", "Leave it better.", "Let it be easy.",
        "Look up for a minute.", "You can change your mind.", "Finish one thing.", "Breathe out longer.",
    )

    /** How people say hello, with the language. */
    val HELLOS = listOf(
        "Hola" to "Spanish", "Bonjour" to "French", "Ciao" to "Italian", "Olá" to "Portuguese", "Hallo" to "German", "Hej" to "Swedish", "Merhaba" to "Turkish",
        "Cześć" to "Polish", "Ahoj" to "Czech", "Szia" to "Hungarian", "Salut" to "Romanian", "Habari" to "Swahili", "Aloha" to "Hawaiian", "Kia ora" to "Māori",
        "Xin chào" to "Vietnamese", "Halo" to "Indonesian", "Moi" to "Finnish", "Tere" to "Estonian", "Sawubona" to "Zulu", "Kamusta" to "Filipino",
    )

    val PROMPTS = listOf(
        "What made you smile today?", "What would you do with a free afternoon?", "Who deserves a thank-you?", "What are you putting off, and why?",
        "Describe today in three words.", "What did you learn this week?", "What does a good morning look like?", "Which small thing can you fix today?",
        "What would you tell yourself a year ago?", "What are you looking forward to?", "When did you last feel proud?", "What can you let go of?",
        "Which place makes you calm?", "What did you notice on the way today?", "What would make tomorrow easier?", "What is one thing you do well?",
    )

    /** A new one each day, and [skipped] further on for each tap. */
    fun <T> pick(list: List<T>, day: Long, skipped: Int): T = list[(day * 7 + skipped).mod(list.size)]
}
