package uz.animem.admin

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.core.view.WindowCompat
import uz.animem.admin.data.AdminSessionManager
import uz.animem.admin.network.AdminApi
import uz.animem.admin.ui.components.AdminIntroOverlay
import uz.animem.admin.ui.components.LiquidAuroraBackground
import uz.animem.admin.ui.screens.AdminLoginScreen
import uz.animem.admin.ui.screens.AdminMainScreen
import uz.animem.admin.ui.theme.AnimemAdminTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val session = AdminSessionManager(this)

        setContent {
            AnimemAdminTheme {
                var token by remember { mutableStateOf(session.getToken()) }
                var label by remember { mutableStateOf(session.getLabel()) }
                var checking by remember { mutableStateOf(token != null) }
                var showIntro by remember { mutableStateOf(true) }

                LaunchedEffect(Unit) {
                    val saved = session.getToken()
                    if (saved != null) {
                        try {
                            val res = AdminApi.checkAuth(saved)
                            if (res.ok && res.data?.authenticated == true) {
                                label = res.data.admin?.label ?: session.getLabel()
                            } else {
                                session.clear()
                                token = null
                            }
                        } catch (_: Exception) {
                            // Keep offline session token if network hiccups
                        } finally {
                            checking = false
                        }
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    LiquidAuroraBackground()

                    AnimatedContent(
                        targetState = Triple(checking, token != null, token ?: ""),
                        transitionSpec = {
                            (fadeIn(tween(340)) + scaleIn(initialScale = 0.97f, animationSpec = tween(340))) togetherWith
                                fadeOut(tween(240))
                        },
                        label = "admin_root_nav"
                    ) { (isChecking, isAuthed, tok) ->
                        when {
                            isChecking -> {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(color = Color.White)
                                }
                            }
                            !isAuthed -> {
                                AdminLoginScreen(
                                    onAuthSuccess = { newToken, email, newLabel ->
                                        session.saveToken(newToken, email, newLabel)
                                        label = newLabel
                                        token = newToken
                                    }
                                )
                            }
                            else -> {
                                AdminMainScreen(
                                    adminToken = tok,
                                    adminLabel = label,
                                    onLogout = {
                                        session.clear()
                                        token = null
                                    }
                                )
                            }
                        }
                    }

                    if (showIntro) {
                        AdminIntroOverlay(onFinished = { showIntro = false })
                    }
                }
            }
        }
    }
}
