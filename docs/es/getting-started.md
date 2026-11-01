# newm: primeros pasos

**Español** · [English](../en/README.md) · [Русский](../ru/README.md) · [Deutsch](../de/getting-started.md)

> Este texto es una traducción automática. ¡Las correcciones son muy bienvenidas!
> La documentación completa está en [inglés](../en/README.md) y en [ruso](../ru/README.md).
> Los menús de newm están hoy en inglés o ruso; las notas de `config.kts` siguen el idioma de tu sistema.

newm es un compositor de Wayland. Un dígito elige una **pared**. Una pared es un gran lienzo de **pantallas**, y una
pantalla es exactamente lo que muestra tu monitor. Las ventanas se colocan solas, hasta cuatro por pantalla; la
siguiente abre una pantalla nueva.

## Instalar y arrancar

Las instrucciones de cada distribución están en [install.md](../en/install.md). Después, en una consola de texto:

```sh
newm
```

## Las primeras teclas

| Teclas | Qué |
|---|---|
| Super, pulsación corta | todas las ventanas a la vez |
| Super+/ | todas las teclas, con búsqueda |
| Super+D | buscar y abrir un programa |
| Super+T o Super+Return | terminal |
| Super+Q, Alt+F4 | cerrar la ventana |
| Super+flechas (o H J K L) | a la ventana en esa dirección; pasada la última: una pantalla vacía |
| Super+Shift+flechas | llevar la ventana contigo |
| Super+Ctrl+flechas | cambiar su tamaño; Super+Ctrl+= iguala otra vez |
| Super+1 … 0 | paredes 1 a 10; el mismo dígito otra vez: volver |
| Super+Shift+dígito | la ventana a esa pared, tú vas con ella |
| Super+Ctrl+dígito | la ventana a esa pared, tú te quedas |
| Super+Tab, Alt+Tab | volver a la ventana anterior |
| Super+Z | la ventana en toda la pantalla, y vuelta |
| Super+F | pantalla completa |
| Super+S | la siguiente disposición de la pantalla |
| Super+Space | la siguiente distribución del teclado |
| Super+V | historial del portapapeles |
| Super+Shift+S, Impr | captura |
| Super+P | bloquear |

En el panel táctil: tres dedos se mueven por la pared, cuatro hacen zoom (arriba y abajo) y cambian de pared (de lado), cinco abren el lanzador.

## Tu configuración

En el primer arranque newm escribe `~/.config/newm/config.kts`, con una nota en cada línea en tu idioma.
Cambia algo y guarda: se aplica al momento. Un error aparece en pantalla con su línea.

Al lado hay estilos listos, una carpeta cada uno ([resumen](../en/templates.md)):

```sh
cd ~/.config/newm
mv config.kts config.kts.bak
cp harbor/config.kts config.kts
```

Si algo falla: [troubleshooting.md](../en/troubleshooting.md), y `newm cmd report` escribe un informe sin datos privados.
