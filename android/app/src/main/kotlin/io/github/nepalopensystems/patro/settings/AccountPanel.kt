package io.github.nepalopensystems.patro.settings

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicSecureTextField
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldDecorator
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.LocalAutofillManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.nepalopensystems.patro.PatroState
import io.github.nepalopensystems.patro.account.Problem
import io.github.nepalopensystems.patro.account.Proof
import io.github.nepalopensystems.patro.account.askGoogle
import io.github.nepalopensystems.patro.ui.BaseText
import io.github.nepalopensystems.patro.ui.Label
import io.github.nepalopensystems.patro.ui.LineIcon
import io.github.nepalopensystems.patro.ui.LocalColors
import io.github.nepalopensystems.patro.ui.LocalFonts
import io.github.nepalopensystems.patro.ui.LocalMetrics
import io.github.nepalopensystems.patro.ui.MainButton
import io.github.nepalopensystems.patro.ui.pressable
import io.github.nepalopensystems.patro.ui.svgPath

private enum class Step { START, SIGN_UP, SIGN_IN, DELETE }

/** Making an account, signing in to one, and leaving it. */
@Composable
internal fun AccountPanel(state: PatroState, modifier: Modifier = Modifier) {
    val account = state.account
    var step by rememberSaveable { mutableStateOf(Step.START) }
    val go = { to: Step ->
        account.problem = null
        account.hasUnsent = false
        step = to
    }
    LaunchedEffect(account.isSignedIn, account.isLeaving) {
        when {
            account.isLeaving -> go(Step.DELETE)
            account.isSignedIn == (step != Step.DELETE) -> go(Step.START)
        }
    }
    LaunchedEffect(account.problem) { if (account.problem == Problem.HAS_PASSWORD) step = Step.SIGN_IN }
    BackHandler(step != Step.START) { go(Step.START) }
    Column(
        modifier
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(top = 14.dp, bottom = LocalMetrics.current.bottom + 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        when (step) {
            Step.START -> if (account.isSignedIn) {
                Yours(state) {
                    go(Step.DELETE)
                }
            } else {
                Start(state) { go(Step.SIGN_UP) }
            }

            Step.SIGN_UP -> EmailForm(state, isNew = true) { go(Step.SIGN_IN) }

            Step.SIGN_IN -> EmailForm(state, isNew = false) { go(Step.SIGN_UP) }

            Step.DELETE -> Delete(state)
        }
    }
}

@Composable
private fun Title(title: String, detail: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Label(
            title,
            Modifier.padding(top = 22.dp),
            size = 24.sp,
            lineHeight = 31.sp,
            weight = FontWeight.Bold,
            align = TextAlign.Center,
            maxLines = 2,
        )
        Label(
            detail,
            Modifier.padding(top = 8.dp, start = 12.dp, end = 12.dp),
            size = 16.5.sp,
            lineHeight = 24.sp,
            color = LocalColors.current.mute,
            align = TextAlign.Center,
            maxLines = 4,
        )
    }
}

@Composable
private fun Note(text: String, modifier: Modifier = Modifier) = Label(
    text,
    modifier.padding(horizontal = 12.dp),
    size = 14.5.sp,
    lineHeight = 20.sp,
    color = LocalColors.current.mute,
    align = TextAlign.Center,
    maxLines = 4,
)

@Composable
private fun ColumnScope.Start(state: PatroState, onEmail: () -> Unit) {
    val colors = LocalColors.current
    val account = state.account
    AccountSky(state)
    Title(
        state.text("पात्रो सबैतिर लैजानुहोस्", "Take Patro everywhere"),
        state.text(
            "थिम, ठाउँ र सेटिङ हरेक फोन, Mac र ब्राउजरमा आफैँ पुग्छ।",
            "Your theme, places and settings follow you to every phone, Mac and browser.",
        ),
    )
    val activity = LocalActivity.current
    if (activity != null) {
        Row(
            Modifier
                .padding(top = 24.dp)
                .fillMaxWidth()
                .height(54.dp)
                .pressable { account.signInWithGoogle({ activity.askGoogle() }) { welcome(state, it) } }
                .background(colors.ink, RoundedCornerShape(18.dp)),
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GoogleMark()
            Label(
                state.text("Google बाट खोल्नुहोस्", "Sign up with Google"),
                size = 17.5.sp,
                weight = FontWeight.SemiBold,
                color = colors.background,
            )
        }
    }
    MainButton(
        state.text("इमेलबाट खोल्नुहोस्", "Sign up with email"),
        Modifier.padding(top = 10.dp).fillMaxWidth(),
        background = colors.bar,
        color = colors.ink,
        onClick = onEmail,
    )
    Trouble(state)
    Label(
        state.text(
            "पहिल्यै खाता छ? यिनै बटनले साइन इन हुन्छ।",
            "Already have an account? The same buttons sign you in.",
        ),
        Modifier.padding(top = 18.dp),
        lineHeight = 22.sp,
        weight = FontWeight.SemiBold,
        align = TextAlign.Center,
        maxLines = 2,
    )
    Note(
        state.text(
            "खाता नबनाए पनि सबै चल्छ। तपाईंको ठ्याक्कै स्थान हामी राख्दैनौँ।",
            "Everything works without an account. We never store your exact location.",
        ),
        Modifier.padding(top = 8.dp),
    )
}

private fun welcome(state: PatroState, isNew: Boolean) = state.say(
    if (isNew) state.text("खाता खुल्यो", "You are signed up") else state.text("साइन इन भयो", "You are signed in"),
)

private val GoogleParts by lazy {
    listOf(
        0xFF4285F4 to "M22.56 12.25c0-.78-.07-1.53-.2-2.25H12v4.26h5.92c-.26 1.37-1.04 2.53-2.21 3.31v2.77h3.57" +
            "c2.08-1.92 3.28-4.74 3.28-8.09z",
        0xFF34A853 to "M12 23c2.97 0 5.46-.98 7.28-2.66l-3.57-2.77c-.98.66-2.23 1.06-3.71 1.06-2.86 0-5.29-1.93" +
            "-6.16-4.53H2.18v2.84C3.99 20.53 7.7 23 12 23z",
        0xFFFBBC05 to "M5.84 14.09c-.22-.66-.35-1.36-.35-2.09s.13-1.43.35-2.09V7.07H2.18C1.43 8.55 1 10.22 1 12" +
            "s.43 3.45 1.18 4.93l2.85-2.22.81-.62z",
        0xFFEA4335 to "M12 5.38c1.62 0 3.06.56 4.21 1.64l3.15-3.15C17.45 2.09 14.97 1 12 1 7.7 1 3.99 3.47 2.18 7.07" +
            "l3.66 2.84c.87-2.6 3.3-4.53 6.16-4.53z",
    ).map { (color, path) -> Color(color) to svgPath(path) }
}

/** Google's mark in its own colours, as Google asks of a sign-in button. */
@Composable
private fun GoogleMark() {
    Box(
        Modifier.size(30.dp).background(Color.White, CircleShape).padding(6.dp).drawBehind {
            scale(size.width / 24, size.height / 24, pivot = Offset.Zero) {
                for ((color, path) in GoogleParts) drawPath(path, color)
            }
        },
    )
}

@Composable
private fun ColumnScope.EmailForm(state: PatroState, isNew: Boolean, onOther: () -> Unit) {
    val account = state.account
    val autofill = LocalAutofillManager.current
    val email = rememberTextFieldState()
    val password = remember { TextFieldState() }
    Title(
        if (isNew) state.text("इमेलबाट खाता", "Sign up with email") else state.text("साइन इन", "Sign in"),
        if (isNew) {
            state.text("इमेल र कम्तीमा ८ अक्षरको पासवर्ड।", "Your email, and a password of at least 8 characters.")
        } else {
            state.text("खाता खोल्दाको इमेल र पासवर्ड।", "The email and password you signed up with.")
        },
    )
    val submit = {
        val address = email.text.toString()
        val secret = password.text.toString()
        if (isNew) {
            account.signUp(address, secret) {
                autofill?.commit()
                welcome(state, it)
            }
        } else {
            account.signIn(address, secret) {
                autofill?.commit()
                welcome(state, isNew = false)
            }
        }
    }
    Field(state, state.text("इमेल", "Email"), email, ContentType.EmailAddress, Modifier.padding(top = 22.dp))
    Field(
        state,
        state.text("पासवर्ड", "Password"),
        password,
        if (isNew) ContentType.NewPassword else ContentType.Password,
        Modifier.padding(top = 10.dp),
        submit,
    )
    Trouble(state)
    MainButton(
        when {
            account.isBusy -> state.text("एकछिन पर्खनुहोस्", "One moment")
            isNew -> state.text("खाता खोल्नुहोस्", "Sign up")
            else -> state.text("साइन इन", "Sign in")
        },
        Modifier.padding(top = 14.dp).fillMaxWidth(),
        onClick = submit,
    )
    Quiet(
        if (isNew) {
            state.text("पहिल्यै खाता छ", "I already have an account")
        } else {
            state.text("नयाँ खाता खोल्ने", "Make a new account")
        },
        onOther,
    )
    if (!isNew) {
        Quiet(state.text("पासवर्ड बिर्सनुभयो?", "Forgot password?")) {
            account.sendPasswordReset(email.text.toString()) {
                state.say(state.text("त्यो इमेल हेर्नुहोस्", "Check that email address"))
            }
        }
    }
}

@Composable
private fun Quiet(text: String, onClick: () -> Unit) {
    Box(
        Modifier.height(48.dp).pressable(onClick = onClick).padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center,
    ) { Label(text, weight = FontWeight.SemiBold, color = LocalColors.current.mute) }
}

/** A field for an email address, or with [onDone] for a password. */
@Composable
private fun Field(
    state: PatroState,
    label: String,
    text: TextFieldState,
    type: ContentType,
    modifier: Modifier = Modifier,
    onDone: (() -> Unit)? = null,
) {
    val colors = LocalColors.current
    val family = LocalFonts.current.text
    val style = remember(colors.ink, family) {
        BaseText.merge(TextStyle(color = colors.ink, fontSize = 18.sp, fontFamily = family))
    }
    val shape = Modifier.height(54.dp).background(colors.bar, RoundedCornerShape(17.dp))
    val hint = @Composable { if (text.text.isEmpty()) Label(label, size = 18.sp, color = colors.mute) }
    val field = modifier.fillMaxWidth().semantics {
        contentDescription = label
        contentType = type
    }
    if (onDone == null) {
        BasicTextField(
            state = text,
            modifier = field,
            textStyle = style,
            keyboardOptions = KeyboardOptions(
                autoCorrectEnabled = false,
                keyboardType = KeyboardType.Email,
                imeAction = ImeAction.Next,
            ),
            lineLimits = TextFieldLineLimits.SingleLine,
            cursorBrush = SolidColor(colors.accent),
            decorator = { inner ->
                Box(shape.padding(horizontal = 18.dp), contentAlignment = Alignment.CenterStart) {
                    hint()
                    inner()
                }
            },
        )
        return
    }
    var isShown by remember { mutableStateOf(false) }
    BasicSecureTextField(
        state = text,
        modifier = field,
        textStyle = style,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
        onKeyboardAction = { onDone() },
        textObfuscationMode = if (isShown) TextObfuscationMode.Visible else TextObfuscationMode.RevealLastTyped,
        cursorBrush = SolidColor(colors.accent),
        decorator = TextFieldDecorator { inner ->
            Row(shape.padding(start = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    hint()
                    inner()
                }
                ShowPassword(state, isShown) { isShown = !isShown }
            }
        },
    )
}

private const val EYE = "M2.5 12S6 5.5 12 5.5 21.5 12 21.5 12 18 18.5 12 18.5 2.5 12 2.5 12z" +
    "M12 9.3a2.7 2.7 0 1 0 0 5.4 2.7 2.7 0 0 0 0-5.4"

@Composable
private fun ShowPassword(state: PatroState, isShown: Boolean, onFlip: () -> Unit) {
    val label = if (isShown) {
        state.text("पासवर्ड लुकाउने", "Hide password")
    } else {
        state.text("पासवर्ड देखाउने", "Show password")
    }
    Box(
        Modifier.size(52.dp).pressable(onClick = onFlip).semantics {
            contentDescription = label
        },
        contentAlignment = Alignment.Center,
    ) {
        LineIcon(if (isShown) "$EYE M4 4l16 16" else EYE, LocalColors.current.mute, size = 22.dp)
    }
}

/** What went wrong, in words that say what to do. */
@Composable
private fun Trouble(state: PatroState) {
    val text = when (state.account.problem ?: return) {
        Problem.NOT_RIGHT -> state.text("इमेल वा पासवर्ड मिलेन", "The email or password is not right")

        Problem.TAKEN -> state.text(
            "यो इमेलको खाता छ। साइन इन गर्नुहोस् वा Google चलाउनुहोस्।",
            "This email already has an account. Sign in, or use Google.",
        )

        Problem.HAS_PASSWORD -> state.text(
            "यो इमेलको पासवर्ड छ। एकपटक त्यसैले साइन इन गर्नुहोस्, त्यसपछि Google चल्छ।",
            "This email has a password. Sign in with it once, and Google will work from then on.",
        )

        Problem.WEAK_PASSWORD -> state.text(
            "पासवर्डमा कम्तीमा ८ अक्षर चाहिन्छ",
            "The password needs at least 8 characters",
        )

        Problem.BAD_EMAIL -> state.text("इमेल ठेगाना मिलेन", "That does not look like an email address")

        Problem.NO_GOOGLE -> state.text(
            "यो फोनमा Google चलेन। इमेलबाट खोल्नुहोस्।",
            "Google did not work on this phone. Use email instead.",
        )

        Problem.OFFLINE -> state.text(
            "इन्टरनेट छैन। जोडिएपछि फेरि गर्नुहोस्।",
            "No internet connection. Try again once you are online.",
        )

        Problem.TOO_MANY -> state.text(
            "धेरै पटक भयो। केही बेरपछि फेरि गर्नुहोस्।",
            "Too many tries. Wait a while and try again.",
        )

        Problem.UNKNOWN -> state.text("भएन। फेरि गर्नुहोस्।", "That did not work. Try again.")
    }
    Label(
        text,
        Modifier.fillMaxWidth().padding(top = 12.dp, start = 4.dp, end = 4.dp).semantics {
            liveRegion = LiveRegionMode.Polite
        },
        size = 15.5.sp,
        lineHeight = 21.sp,
        weight = FontWeight.SemiBold,
        color = LocalColors.current.red,
        maxLines = 3,
    )
}

@Composable
private fun ColumnScope.Yours(state: PatroState, onDelete: () -> Unit) {
    val account = state.account
    val colors = LocalColors.current
    AccountSky(state)
    Title(
        state.text("तपाईंको रोजाइ सुरक्षित छ", "Your choices are saved"),
        state.text(
            "अर्को फोन वा Mac मा यही खाताले खोल्नुहोस्।",
            "Sign in with the same account on any other device.",
        ),
    )
    val email = account.login?.email.orEmpty()
    if (email.isNotEmpty()) {
        Label(email, Modifier.padding(top = 12.dp), weight = FontWeight.SemiBold, align = TextAlign.Center)
    }
    if (account.hasUnsent) {
        Note(
            state.text(
                "पछिल्ला केही परिवर्तन खातामा पुगेका छैनन्। अहिले साइन आउट गरे ती हराउँछन्।",
                "Your latest changes have not reached your account yet. Signing out now loses them.",
            ),
            Modifier.padding(top = 16.dp),
        )
    }
    Trouble(state)
    MainButton(
        when {
            account.isBusy -> state.text("एकछिन पर्खनुहोस्", "One moment")
            account.hasUnsent -> state.text("जसरी पनि साइन आउट", "Sign out anyway")
            else -> state.text("साइन आउट", "Sign out")
        },
        Modifier.padding(top = 24.dp).fillMaxWidth(),
        background = colors.bar,
        color = colors.ink,
    ) {
        account.signOut(evenUnsent = account.hasUnsent) {
            state.say(state.text("अब यो फोनमा मात्र", "Now on this phone only"))
        }
    }
    Box(
        Modifier.padding(top = 6.dp).heightIn(min = 48.dp).pressable(onClick = onDelete).padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center,
    ) { Label(state.text("खाता मेटाउनुहोस्", "Delete account"), weight = FontWeight.SemiBold, color = colors.red) }
    Note(
        state.text(
            "खाता मेटाए पनि यो फोनको सेटिङ रहन्छ।",
            "Deleting the account leaves this phone’s settings as they are.",
        ),
        Modifier.padding(top = 4.dp),
    )
}

@Composable
private fun ColumnScope.Delete(state: PatroState) {
    val account = state.account
    val colors = LocalColors.current
    val activity = LocalActivity.current
    val password = remember { TextFieldState() }
    Title(
        state.text("खाता मेटाउने?", "Delete your account?"),
        state.text(
            "खातामा राखिएका सेटिङ, ठाउँ र थिम सधैँका लागि मेटिन्छन्। यो फोनमा भएका रहन्छन्।",
            "The settings, places and themes in your account are deleted for good. What is on this phone stays.",
        ),
    )
    val byPassword = account.login?.hasPassword != false
    val submit = {
        account.delete({
            if (byPassword) Proof.Password(password.text.toString()) else activity?.askGoogle()?.let(Proof::Google)
        }) { state.say(state.text("खाता मेटियो", "Your account is deleted")) }
    }
    if (byPassword) {
        Field(
            state,
            state.text("पासवर्ड", "Password"),
            password,
            ContentType.Password,
            Modifier.padding(top = 22.dp),
            submit,
        )
    }
    Trouble(state)
    MainButton(
        if (account.isBusy) {
            state.text(
                "एकछिन पर्खनुहोस्",
                "One moment",
            )
        } else {
            state.text("खाता मेटाउनुहोस्", "Delete account")
        },
        Modifier.padding(top = 18.dp).fillMaxWidth(),
        background = colors.red,
        // White in the light, dark on the pale red of the dark.
        color = colors.background,
        onClick = submit,
    )
}
