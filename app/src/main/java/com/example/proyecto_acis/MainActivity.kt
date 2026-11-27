package com.example.proyecto_acis

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModelProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import com.example.proyecto_acis.ui.screens.cuenta.PantallasCuenta
import com.example.proyecto_acis.ui.viewmodel.cuenta.CuentasViewModel
import com.example.proyecto_acis.ui.navigation.AcisApp
import com.example.proyecto_acis.ui.theme.ProyectoACISTheme
import com.example.proyecto_acis.ui.viewmodel.catalogo.CatastroViewModel
import com.example.proyecto_acis.ui.viewmodel.clima.ClimaViewModel
import com.example.proyecto_acis.ui.viewmodel.ordenes.OrdenesViewModel
import com.example.proyecto_acis.ui.viewmodel.AcisViewModelFactory

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as AcisApplication).container
        val fabrica = AcisViewModelFactory(container)
        val cuentas = ViewModelProvider(this, fabrica)[CuentasViewModel::class.java]
        setContent {
            ProyectoACISTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    var demo by rememberSaveable { mutableStateOf(false) }
                    BackHandler(enabled = demo) { demo = false }
                    if (demo) {
                        val ordenes = remember { ViewModelProvider(this@MainActivity, fabrica)[OrdenesViewModel::class.java] }
                        val catastro = remember { ViewModelProvider(this@MainActivity, fabrica)[CatastroViewModel::class.java] }
                        val clima = remember { ViewModelProvider(this@MainActivity, fabrica)[ClimaViewModel::class.java] }
                        Column(Modifier.padding(innerPadding)) {
                            TextButton(onClick = { demo = false }) { Text("← Volver a cuentas · demostración local") }
                            AcisApp(ordenes, catastro, clima, Modifier.weight(1f))
                        }
                    } else PantallasCuenta(cuentas, fabrica, onDemo = { demo = true }, modifier = Modifier.padding(innerPadding))
                }
            }
        }
    }
}
