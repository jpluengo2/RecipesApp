param(
    [switch]$DryRun,
    [switch]$ShowSamples
)

$ErrorActionPreference = "Stop"
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8

$repoRoot = "F:\Android_Proyectos\RecipesApp"
$recipesPath = Join-Path $repoRoot "app\src\main\res\raw\recetas.json"
$categoriesPath = Join-Path $repoRoot "app\src\main\res\raw\categorias.json"

function Remove-Accents([string]$text) {
    if ([string]::IsNullOrEmpty($text)) { return "" }
    $norm = $text.Normalize([System.Text.NormalizationForm]::FormD)
    $sb = New-Object System.Text.StringBuilder
    foreach ($ch in $norm.ToCharArray()) {
        if ([System.Globalization.CharUnicodeInfo]::GetUnicodeCategory($ch) -ne [System.Globalization.UnicodeCategory]::NonSpacingMark) {
            [void]$sb.Append($ch)
        }
    }
    return $sb.ToString().ToLowerInvariant()
}

# 65 Categorías Maestras Depuradas y Equilibradas
$taxonomy = @(
    # Bebidas y Cócteles
    @{ id = 1;  name = "Cócteles con Alcohol";            imagePath = "cat_coctel.jpg" },
    @{ id = 2;  name = "Bebidas sin Alcohol";             imagePath = "cat_mocktail.jpg" },
    @{ id = 3;  name = "Batidos y Smoothies";             imagePath = "cat_batido.jpg" },
    @{ id = 4;  name = "Café, Té e Infusiones";           imagePath = "cat_cafe_te.jpg" },

    # Postres y Repostería
    @{ id = 5;  name = "Tartas y Pasteles de Chocolate";  imagePath = "cat_tarta_chocolate.jpg" },
    @{ id = 6;  name = "Tarta de Queso";                  imagePath = "cat_tarta_queso.jpg" },
    @{ id = 7;  name = "Tartas de Frutas";                imagePath = "cat_tarta_fruta.jpg" },
    @{ id = 8;  name = "Pasteles y Bizcochos";            imagePath = "cat_bizcocho.jpg" },
    @{ id = 9;  name = "Galletas y Pastas";               imagePath = "cat_galletas.jpg" },
    @{ id = 10; name = "Helados y Sorbetes";              imagePath = "cat_helado.jpg" },
    @{ id = 11; name = "Flanes, Pudines y Mousses";       imagePath = "cat_flan.jpg" },
    @{ id = 12; name = "Chocolate, Bombones y Dulces";    imagePath = "cat_chocolate.jpg" },
    @{ id = 13; name = "Mermeladas, Compotas y Chutneys"; imagePath = "cat_mermelada.jpg" },
    @{ id = 14; name = "Fruta Fresca y Asada";            imagePath = "cat_fruta_fresca.jpg" },

    # Panadería y Desayunos
    @{ id = 15; name = "Pan Casero y Focaccia";           imagePath = "cat_pan.jpg" },
    @{ id = 16; name = "Bollos, Muffins y Hojaldre";      imagePath = "cat_muffins.jpg" },
    @{ id = 17; name = "Tortitas, Crepes y Gofres";       imagePath = "cat_tortitas.jpg" },
    @{ id = 18; name = "Huevos y Tortillas";              imagePath = "cat_huevos.jpg" },
    @{ id = 19; name = "Desayunos y Granola";             imagePath = "cat_desayuno.jpg" },

    # Salsas, Aderezos y Condimentos
    @{ id = 20; name = "Salsas y Mojos";                  imagePath = "cat_salsas.jpg" },
    @{ id = 21; name = "Vinagretas y Aderezos";           imagePath = "cat_vinagreta.jpg" },
    @{ id = 22; name = "Salsas Picantes y Dips";          imagePath = "cat_salsa_picante.jpg" },
    @{ id = 23; name = "Encurtidos y Conservas";          imagePath = "cat_encurtidos.jpg" },
    @{ id = 24; name = "Especias, Rubs y Básicos";        imagePath = "cat_especias.jpg" },

    # Entrantes, Ensaladas y Cuchara
    @{ id = 25; name = "Ensaladas";                       imagePath = "cat_ensalada_verde.jpg" },
    @{ id = 26; name = "Sopas y Caldos";                  imagePath = "cat_sopa.jpg" },
    @{ id = 27; name = "Purés y Cremas de Verduras";      imagePath = "cat_crema_verduras.jpg" },
    @{ id = 28; name = "Tostadas, Bruschettas y Canapés"; imagePath = "cat_tostadas.jpg" },
    @{ id = 29; name = "Quesos y Aperitivos";             imagePath = "cat_quesos.jpg" },
    @{ id = 30; name = "Quiches, Empanadas y Tartas Saladas"; imagePath = "cat_quiche.jpg" },

    # Comida Callejera y Mundo
    @{ id = 31; name = "Tacos, Fajitas y Cocina Mexicana"; imagePath = "cat_tacos.jpg" },
    @{ id = 32; name = "Sándwiches y Bocadillos";         imagePath = "cat_sandwich.jpg" },
    @{ id = 33; name = "Hamburguesas";                    imagePath = "cat_hamburguesa.jpg" },
    @{ id = 34; name = "Pizza y Panes Planos";            imagePath = "cat_pizza.jpg" },

    # Pastas, Arroces y Cereales
    @{ id = 35; name = "Espaguetis y Pasta Larga";        imagePath = "cat_espaguetis.jpg" },
    @{ id = 36; name = "Pasta Corta y al Horno";          imagePath = "cat_macarrones.jpg" },
    @{ id = 37; name = "Fideos y Salteados Asiáticos";    imagePath = "cat_noodles.jpg" },
    @{ id = 38; name = "Arroces y Paellas";               imagePath = "cat_paella.jpg" },
    @{ id = 39; name = "Risotto";                         imagePath = "cat_risotto.jpg" },
    @{ id = 40; name = "Cereales y Semillas";             imagePath = "cat_quinoa_cuscus.jpg" },

    # Legumbres y Verduras
    @{ id = 41; name = "Legumbres y Potajes";             imagePath = "cat_legumbres.jpg" },
    @{ id = 42; name = "Patatas y Tubérculos";            imagePath = "cat_patatas.jpg" },
    @{ id = 43; name = "Setas y Champiñones";             imagePath = "cat_setas.jpg" },
    @{ id = 44; name = "Tomates, Pimientos y Berenjenas"; imagePath = "cat_tomate.jpg" },
    @{ id = 45; name = "Calabaza, Calabacín y Maíz";      imagePath = "cat_calabaza.jpg" },
    @{ id = 46; name = "Verduras Asadas y Guarniciones";  imagePath = "cat_verduras_asadas.jpg" },

    # Pescados y Mariscos
    @{ id = 47; name = "Salmón";                          imagePath = "cat_salmon.jpg" },
    @{ id = 48; name = "Atún";                            imagePath = "cat_atun.jpg" },
    @{ id = 49; name = "Pescado Blanco y Bacalao";        imagePath = "cat_pescado_blanco.jpg" },
    @{ id = 50; name = "Pescado Azul y Sardinas";         imagePath = "cat_sardinas.jpg" },
    @{ id = 51; name = "Camarones y Gambas";              imagePath = "cat_gambas.jpg" },
    @{ id = 52; name = "Langosta, Cangrejo y Mariscos";   imagePath = "cat_langosta.jpg" },
    @{ id = 53; name = "Mejillones, Almejas y Vieiras";   imagePath = "cat_mejillones.jpg" },
    @{ id = 54; name = "Pulpo, Calamar y Crudos";         imagePath = "cat_calamar.jpg" },

    # Aves y Carnes
    @{ id = 55; name = "Pollo Asado y a la Parrilla";     imagePath = "cat_pollo_asado.jpg" },
    @{ id = 56; name = "Guisos y Pollo en Salsa";         imagePath = "cat_pollo_guisado.jpg" },
    @{ id = 57; name = "Pavo";                            imagePath = "cat_pavo_asado.jpg" },
    @{ id = 58; name = "Pato y Otras Aves";               imagePath = "cat_pato.jpg" },
    @{ id = 59; name = "Bistec, Filetes y Solomillo";     imagePath = "cat_bistec.jpg" },
    @{ id = 60; name = "Estofados y Guisos de Carne";     imagePath = "cat_estofado_res.jpg" },
    @{ id = 61; name = "Costillas";                       imagePath = "cat_costillas.jpg" },
    @{ id = 62; name = "Cerdo y Chuletas";                imagePath = "cat_cerdo_asado.jpg" },
    @{ id = 63; name = "Cordero";                         imagePath = "cat_cordero.jpg" },
    @{ id = 64; name = "Salchichas y Embutidos";          imagePath = "cat_salchichas.jpg" },

    # Fallback
    @{ id = 65; name = "Otros Platos";                    imagePath = "cat_generico.jpg" }
)

$imgByCat = @{}
foreach ($c in $taxonomy) { $imgByCat[$c.name] = $c.imagePath }

function Test-AnyPattern([string]$text, [string[]]$patterns) {
    if ([string]::IsNullOrEmpty($text)) { return $false }
    foreach ($p in $patterns) {
        if ($text -match $p) { return $true }
    }
    return $false
}

function Classify-Recipe($recipe) {
    $title = Remove-Accents $recipe.Titulo
    $desc  = Remove-Accents $recipe.Descripcion
    $tags  = Remove-Accents $recipe.Categorias
    $ingr  = Remove-Accents $recipe.Ingredientes

    $isStrictDessert = ($tags -match '\bpostre\b')
    $isCocktailTag = ($tags -match '\b(coctel|cocteles|bebida alcoholica|licor|ginebra|vodka|tequila|ron|bourbon|whisky|champan|sangria|vino caliente|ponche|martini|margarita)\b') -and -not ($tags -match '\b(cena|plato principal|ensalada|sopa|guarnicion)\b')

    # =========================================================================
    # NIVEL 1: BEBIDAS Y CÓCTELES
    # =========================================================================
    if (Test-AnyPattern $title @('\bbatido(s)?\b','\bsmoothie(s)?\b','\blicuado(s)?\b','\bmilkshake(s)?\b','\bmalteada(s)?\b')) {
        return "Batidos y Smoothies"
    }
    if (Test-AnyPattern $title @('\bchocolate caliente\b','\bcacao caliente\b','\bhot chocolate\b','\bcafe\b','\bespresso\b','\bcapuchino\b','\bcappuccino\b','\blatte\b','\bchai\b','\bmatcha\b','\binfusion(es)?\b','\bte helado\b','\bte verde\b','\bte negro\b','\bte de\b','\bte con\b')) {
        if (-not (Test-AnyPattern $title @('\bpastel\b','\btarta\b','\btorta\b','\bbizcocho\b','\bhelado\b','\bsorbete\b','\bgalleta(s)?\b','\bbrownie(s)?\b','\bmuffin(s)?\b','\bpudin\b','\bflan\b','\bmousse\b','\bsalsa\b','\bglaseado\b','\bmasa\b','\bpollo\b','\bpavo\b','\bcerdo\b','\bsalmon\b','\bcordero\b','\bfilete\b','\bsopa\b','\bensalada\b','\bpato\b'))) {
            return "Café, Té e Infusiones"
        }
    }
    if (Test-AnyPattern $title @('\bcoctel(es)?\b','\bmargarita(s)?\b','\bmojito(s)?\b','\bsangria(s)?\b','\bmartini(s)?\b','\bnegroni(s)?\b','\bdaiquiri(s)?\b','\bmanhattan\b','\bjulepe\b','\bmimosa(s)?\b','\bspritz\b','\bbellini\b','\bcosmopolitan\b','\bmichelada\b','\bbloody mary\b','\bold fashioned\b','\bwhiskey sour\b','\bpina colada\b','\bponche\b','\bgin tonic\b','\bvin(o)? caliente\b','\bvino especiado\b','\bsidra especiada\b','\bsidra de\b','\bgrog\b','\bpaloma\b','\bcaipirinha\b','\baperol\b','\bcampari\b','\bmezcal\b','\bchampan\b','\bprosecco\b','\blicor de\b')) {
        if (-not (Test-AnyPattern $title @('\bcamaron(es)?\b','\bgamba(s)?\b','\bmarisco(s)?\b','\bsalsa\b','\bvinagreta\b','\bpastel\b','\btarta\b','\bhelado\b','\bsorbete\b','\bpollo\b','\bpavo\b','\bcerdo\b','\bternera\b','\bsalmon\b','\bcordero\b','\bpato\b','\bostras?\b','\bensalada\b','\bsopa\b','\bmermelada\b','\bcompota\b','\bchutney\b','\bgalleta(s)?\b','\bpudin\b','\bfruta\b'))) {
            if ($title -match '\bsin alcohol\b' -or ($tags -match '\bsin alcohol\b' -and -not ($tags -match '\bcoctel\b'))) {
                return "Bebidas sin Alcohol"
            }
            return "Cócteles con Alcohol"
        }
    }
    if (Test-AnyPattern $title @('\blimonada(s)?\b','\bnaranjada(s)?\b','\bhorchata\b','\bagua fresca\b','\bagua de\b','\brefresco(s)?\b','\bmocktail(s)?\b','\bzumo(s)?\b','\bjugo(s)? de\b','\bjarabe de\b','\bsirope de\b','\balmibar de\b','\bgranizado(s)?\b','\bshrub\b','\bsoda de\b','\btonica\b')) {
        if (-not (Test-AnyPattern $title @('\bsalsa\b','\bpastel\b','\btarta\b','\bpollo\b','\bcerdo\b','\bpescado\b','\bsalmon\b','\bensalada\b'))) {
            return "Bebidas sin Alcohol"
        }
    }
    if ($isCocktailTag -and -not $isStrictDessert -and -not (Test-AnyPattern $title @('\bsalsa\b','\bvinagreta\b','\baderezo\b','\bensalada\b','\bsopa\b','\bpastel\b','\btarta\b','\bgalleta\b','\bhelado\b','\bpollo\b','\bcerdo\b','\bpescado\b','\bcamaron\b','\bqueso\b','\bfruta\b'))) {
        if ($tags -match '\b(coctel|bebida alcoholica|ron|vodka|ginebra|tequila|bourbon|whisky|champan|sangria|licor)\b') {
            return "Cócteles con Alcohol"
        }
        return "Bebidas sin Alcohol"
    }

    # =========================================================================
    # NIVEL 2: MERMELADAS, COMPOTAS, CHUTNEYS Y ENCURTIDOS
    # =========================================================================
    if (Test-AnyPattern $title @('\bmermelada(s)?\b','\bcompota(s)?\b','\bconfitura(s)?\b','\bjalea(s)?\b','\bchutney(s)?\b','\bconserva(s)? de\b','\bmembrillo\b','\bcurd de\b')) {
        if (-not (Test-AnyPattern $title @('\bpastel\b','\btarta\b','\bgalleta(s)?\b','\bpollo\b','\bpato\b','\bcerdo\b','\bcordero\b','\bpavo\b','\bqueso\b','\bsandwich\b','\btostada\b'))) {
            return "Mermeladas, Compotas y Chutneys"
        }
    }
    if (Test-AnyPattern $title @('\bencurtido(s)?\b','\bencurtida(s)?\b','\bpepinillo(s)?\b','\bkimchi\b','\bchucrut\b','\bsauerkraut\b','\blimones en conserva\b','\bescabeche\b')) {
        if (-not (Test-AnyPattern $title @('\bensalada\b','\bsandwich\b','\bhamburguesa\b','\btaco(s)?\b','\bpollo\b','\bcerdo\b','\bpescado\b','\batun\b','\bsardina(s)?\b'))) {
            return "Encurtidos y Conservas"
        }
    }

    # =========================================================================
    # NIVEL 3: SALSAS, VINAGRETAS, DIPS Y ESPECIAS
    # =========================================================================
    if (Test-AnyPattern $title @('^vinagreta\b','\bvinagreta de\b','\bvinagreta\b','^aderezo\b','\baderezo de\b','^alino\b','\balino de\b','\bdressing\b')) {
        if (-not (Test-AnyPattern $title @('\bensalada\b','\bpollo\b','\bsalmon\b','\batun\b','\bpescado\b','\bcamaron\b','\bpasta\b','\barroz\b','\bpatata\b','\bpapa\b','\bverdura\b','\besparrago\b','\btomate\b','\bberenjena\b','\bcalabaza\b','\bfrijol\b','\bgarbanzo\b','\blenteja\b','\bfilete\b','\bcerdo\b','\bcordero\b'))) {
            return "Vinagretas y Aderezos"
        }
    }
    if (Test-AnyPattern $title @('\bguacamole\b','\bhummus\b','\bbaba ganoush\b','\bpico de gallo\b','\btapenade\b','\bdip\b','\bdips\b','\buntable\b','\bsalsa picante\b','\bsriracha\b','\bharissa\b','\bsambal\b','\baceite de chile\b','\bsalsa de habanero\b','\bsalsa de jalapeno\b','\bsalsa de chile\b','\bsalsa brava\b')) {
        if (-not (Test-AnyPattern $title @('\btaco(s)?\b','\bburrito(s)?\b','\bnachos\b','\bpollo\b','\bcerdo\b','\bternera\b','\bcordero\b','\bpescado\b','\bsalmon\b','\bcamaron\b','\bensalada\b','\bsandwich\b','\bhamburguesa\b','\bsopa\b','\bfideos\b','\bpasta\b'))) {
            return "Salsas Picantes y Dips"
        }
    }
    if (Test-AnyPattern $title @('^salsa\b','^mojo\b','^pesto\b','^chimichurri\b','^alioli\b','^aioli\b','^mayonesa\b','^holandesa\b','^bechamel\b','^gravy\b','^gremolata\b','^romesco\b','^tzatziki\b','^raita\b','^tahini\b','^glaseado\b','^marinado\b','^adobo\b','^salsa de\b','\bsalsa barbacoa\b','\bsalsa marinara\b','\bsalsa bolonesa\b','\bsalsa de arandanos\b','\bsalsa de tomate\b','\bsalsa de caramelo\b','\bsalsa de chocolate\b','\bsalsa verde\b','\bsalsa roja\b','\bsalsa agridulce\b')) {
        if (-not (Test-AnyPattern $title @('\bpollo\b','\bpavo\b','\bpato\b','\bcerdo\b','\bternera\b','\bres\b','\bcordero\b','\bfilete\b','\bbistec\b','\bsolomillo\b','\bcostilla\b','\bchuleta\b','\bsalchicha\b','\bhamburguesa\b','\balbondiga\b','\bsalmon\b','\batun\b','\bbacalao\b','\bpescado\b','\bmahi\b','\bmerluza\b','\blubina\b','\bcamaron\b','\bgamba\b','\blangosta\b','\bcangrejo\b','\bmejillon\b','\balmeja\b','\bvieira\b','\bpulpo\b','\bcalamar\b','\bespagueti\b','\bmacarron\b','\bpasta\b','\blasana\b','\bravioli\b','\bgnocchi\b','\bnoqui\b','\bfideo\b','\barroz\b','\bpaella\b','\brisotto\b','\bpizza\b','\btaco\b','\benchilada\b','\bsandwich\b','\bensalada\b','\bsopa\b','\bpastel\b','\btarta\b','\bhelado\b','\bcrepe\b','\btortita\b','\bpudin\b','\bflan\b','\bgalleta\b','\bpatata\b','\bpapa\b','\bberenjena\b','\bcalabaza\b','\bcoliflor\b','\btofu\b','\bhuevo\b'))) {
            return "Salsas y Mojos"
        }
    }
    if (Test-AnyPattern $title @('\bmezcla de especias\b','\bsazonador\b','\brub\b','\bza''atar\b','\bzaatar\b','\bdukkah\b','\bgaram masala\b','\bpolvo de curry\b','\bsal de\b','\bsal aromatica\b','\bsalmuera\b','\bsofrito\b','\bmantequilla clarificada\b','\bghee\b','\bmantequilla de\b','\bmantequilla compuesta\b','\baceite de ajo\b','\baceite de hierbas\b','\baceite aromatizado\b','\bmasa de pizza\b','\bmasa para\b','\bmasa quebrada\b','\bmasa pastelera\b','\bmasa de tarta\b','\bmasa base\b','\bmasa de hojaldre\b','\bcorteza de\b','\bmigas de\b','\bpicatostes\b','\bcrutones\b','\bcroutons\b')) {
        if (-not (Test-AnyPattern $title @('\bchocolate\b','\bpollo\b','\bcerdo\b','\bpescado\b','\bsalmon\b','\bfilete\b','\bcordero\b','\bpastel\b','\btarta\b','\bensalada\b','\bsopa\b','\bpizza de\b','\bpizza con\b'))) {
            return "Especias, Rubs y Básicos"
        }
    }

    # =========================================================================
    # NIVEL 4: POSTRES Y REPOSTERÍA
    # =========================================================================
    if (Test-AnyPattern $title @('\bbrownie(s)?\b','\bcoulant\b','\btarta de chocolate\b','\bpastel de chocolate\b','\btorta de chocolate\b','\bbizcocho de chocolate\b','\bchocolate cake\b')) {
        return "Tartas y Pasteles de Chocolate"
    }
    if (Test-AnyPattern $title @('\btarta de queso\b','\bpastel de queso\b','\bcheesecake\b','\bquesada\b')) {
        return "Tarta de Queso"
    }
    if (Test-AnyPattern $title @('\bhelado(s)?\b','\bhelada(s)?\b','\bsorbete(s)?\b','\bpolo(s)?\b','\bpaleta(s)?\b','\bgranita\b','\bgelato\b','\bparfait(s)?\b','\bsemifrio\b','\bsundae\b','\bice cream\b','\bsherbet\b')) {
        if (-not (Test-AnyPattern $title @('\bte helado\b','\bcafe helado\b','\blimonada\b','\bcoctel\b'))) {
            return "Helados y Sorbetes"
        }
    }
    if (Test-AnyPattern $title @('\bgalleta(s)?\b','\bcookie(s)?\b','\bbiscotti\b','\bshortbread\b','\bmacaron(s)?\b','\bsable(s)?\b','\bpastas de te\b','\balfajor(es)?\b','\bpolvoron(es)?\b')) {
        if (-not (Test-AnyPattern $title @('\bhelado\b','\btarta\b','\bpastel\b','\bgalletas saladas\b'))) {
            return "Galletas y Pastas"
        }
    }
    if (Test-AnyPattern $title @('\bflan(es)?\b','\bpudin(es)?\b','\bpudding\b','\bpanna cotta\b','\bnatillas\b','\bcreme brulee\b','\bcrema catalana\b','\bmousse(s)?\b','\btiramisu\b','\barroz con leche\b','\bcustard\b','\bcrema inglesa\b','\bpavlovas?\b','\btrifle\b','\bpot(s)? de creme\b','\bsouffle\b','\bcrema de frambuesa\b','\bcrema de limon\b','\bcrema de chocolate\b','\bcrema pastelera\b')) {
        if (-not (Test-AnyPattern $title @('\bqueso\b','\bmaiz\b','\bverdura\b','\bespinaca\b','\bchampinon\b','\bsalmon\b','\bpatata\b','\bpan salado\b'))) {
            return "Flanes, Pudines y Mousses"
        }
    }
    if (Test-AnyPattern $title @('\btrufa(s)? de chocolate\b','\bbombon(es)?\b','\bfudge\b','\bcaramelo(s)?\b','\btoffee\b','\bpraline\b','\bbrittle\b','\bcorteza.*chocolate\b','\bbarra(s)? de chocolate\b','\bhuevos de chocolate\b','\bmalvavisco(s)?\b','\bmerengue(s)?\b','\bturron\b','\bmazapan\b','\bpanforte\b','\bchurro(s)?\b','\btorrija(s)?\b','\brosquilla(s)?\b','\bdonut(s)?\b','\bbunuelo(s)?\b','\bbeignet(s)?\b','\bprofiterol\b','\bchocolate\b')) {
        if (Test-AnyPattern $title @('\bpastel\b','\btarta\b','\btorta\b','\bbizcocho\b','\bcupcake\b','\bbundt\b')) {
            return "Tartas y Pasteles de Chocolate"
        }
        if (-not (Test-AnyPattern $title @('\bpollo\b','\bcerdo\b','\bcordero\b','\bternera\b','\bchile\b','\bmole\b','\bsalsa\b','\bbatido\b','\bcoctel\b','\bhelado\b','\bmuffin\b','\bpan\b','\btortita\b','\bcrepe\b','\bgofre\b'))) {
            return "Chocolate, Bombones y Dulces"
        }
    }
    if (Test-AnyPattern $title @('\btarta(s)?\b','\bpie\b','\bcrumble\b','\bcrisp\b','\bcobbler\b','\bgalette\b','\bclafoutis\b','\bstrudel\b','\btatin\b','\bcrostata\b')) {
        if (Test-AnyPattern $title @('\bchocolate\b','\bcacao\b')) {
            return "Tartas y Pasteles de Chocolate"
        }
        if (Test-AnyPattern $title @('\bqueso\b','\bricota\b','\bricotta\b','\bmascarpone\b') -and -not (Test-AnyPattern $title @('\bmanzana\b','\bpera\b','\bcereza\b','\bfresa\b','\bmelocoton\b','\barandano\b','\bframbuesa\b','\bzarzamora\b','\bmora\b','\bciruela\b','\bhigo\b','\balbaricoque\b','\blimon\b','\bnaranja\b','\bruibarbo\b','\bplatano\b','\bcalabaza\b','\btomate\b','\bcebolla\b','\bespinaca\b','\bchampinon\b','\bpuerro\b','\btocino\b','\bjamon\b','\bpollo\b'))) {
            return "Tarta de Queso"
        }
        if (Test-AnyPattern $title @('\btomate\b','\bcebolla\b','\bespinaca\b','\bchampinon\b','\bseta\b','\bpuerro\b','\bcalabacin\b','\bberenjena\b','\btocino\b','\bjamon\b','\bpollo\b','\bsalmon\b','\batun\b','\besparrago\b','\bqueso de cabra\b','\bsalada\b') -and -not $isStrictDessert) {
            return "Quiches, Empanadas y Tartas Saladas"
        }
        return "Tartas de Frutas"
    }
    if (Test-AnyPattern $title @('\bpastel(es)?\b','\btorta(s)?\b','\bbizcocho(s)?\b','\bcupcake(s)?\b','\bbundt\b','\bcake\b','\bshortcake\b','\bbrazo de gitano\b','\bqueque\b','\bmagdalena\b')) {
        if (Test-AnyPattern $title @('\bcarne\b','\bcostilla\b','\bpollo\b','\bcangrejo\b','\bpescado\b','\bsalmon\b','\bpatata\b','\bpapa\b','\bmaiz\b','\bsalado\b','\bverdura\b','\bcalabacin\b','\bespinaca\b','\bfrijol\b') -and -not $isStrictDessert) {
            if ($title -match '\bcangrejo\b') { return "Langosta, Cangrejo y Mariscos" }
            if ($title -match '\bcarne\b') { return "Estofados y Guisos de Carne" }
            return "Quiches, Empanadas y Tartas Saladas"
        }
        if (Test-AnyPattern $title @('\bchocolate\b','\bcacao\b')) {
            return "Tartas y Pasteles de Chocolate"
        }
        if (Test-AnyPattern $title @('\bmanzana\b','\bpera\b','\bcereza\b','\bfresa\b','\bmelocoton\b','\barandano\b','\bframbuesa\b','\bmora\b','\bciruela\b','\bhigo\b','\balbaricoque\b','\bruibarbo\b') -and ($title -match '\bpastel de\b' -and $tags -match '\bpie\b')) {
            return "Tartas de Frutas"
        }
        return "Pasteles y Bizcochos"
    }

    # =========================================================================
    # NIVEL 5: PANADERÍA, DESAYUNOS Y HUEVOS
    # =========================================================================
    if (Test-AnyPattern $title @('\btortita(s)?\b','\bpancake(s)?\b','\bcrepe(s)?\b','\bgofre(s)?\b','\bwaffle(s)?\b','\btostada(s)? francesa(s)?\b','\bblini(s)?\b','\bpanqueque(s)?\b')) {
        return "Tortitas, Crepes y Gofres"
    }
    if (Test-AnyPattern $title @('\bmuffin(s)?\b','\bmagdalena(s)?\b','\bscone(s)?\b','\bbollo(s)?\b','\bpanecillo(s)?\b','\bbrioche\b','\bcroissant(s)?\b','\bhojaldre\b','\bbagel(s)?\b','\bpretzel(s)?\b','\brollo(s)? de canela\b','\bpalmerita(s)?\b','\bbiscuit(s)?\b','\bpopover(s)?\b')) {
        if (-not (Test-AnyPattern $title @('\bsandwich\b','\bpollo\b','\bcerdo\b','\bternera\b','\bsalmon\b','\bhuevo(s)?\b','\bqueso\b'))) {
            return "Bollos, Muffins y Hojaldre"
        }
    }
    if (Test-AnyPattern $title @('^pan\b','\bpan de\b','\bpan casero\b','\bhogaza\b','\bbaguette\b','\bfocaccia\b','\bchapata\b','\bciabatta\b','\bmasa madre\b','\bpan dulce\b','\bpan rapido\b','\bnaan\b','\bpita casera\b','\bchall?ah\b')) {
        if (-not (Test-AnyPattern $title @('\bsandwich\b','\bbocadillo\b','\bpudin de pan\b','\bsopa de pan\b','\bensalada de pan\b','\btostada\b','\bpollo\b','\bcerdo\b','\bpavo\b','\bternera\b','\bpescado\b','\bsalmon\b','\bcamaron\b','\bqueso\b','\bhuevo\b'))) {
            return "Pan Casero y Focaccia"
        }
    }
    if (Test-AnyPattern $title @('\bgranola\b','\bavena\b','\bporridge\b','\bmuesli\b','\bdesayuno\b','\bbrunch\b','\byogur con\b','\byogurt con\b')) {
        if (-not (Test-AnyPattern $title @('\bgalleta(s)?\b','\bpastel\b','\btarta\b','\bpollo\b','\bcordero\b','\bsalsa\b','\bensalada\b'))) {
            return "Desayunos y Granola"
        }
    }
    if (Test-AnyPattern $title @('\bfrittata\b','\bomelet(te)?\b','\btortilla de\b','\btortilla espanola\b','\btortilla francesa\b','\bshakshuka\b','\bhuevo(s)?\b')) {
        if (-not (Test-AnyPattern $title @('\bchocolate\b','\bpastel\b','\btarta\b','\bhelado\b','\bgalleta\b','\bsopa de tortilla\b','\bchips de tortilla\b','\btaco\b','\bsandwich\b','\bensalada\b','\bfideos\b','\barroz\b','\bpollo\b','\bcerdo\b','\bpescado\b','\bsalmon\b'))) {
            return "Huevos y Tortillas"
        }
    }

    # =========================================================================
    # NIVEL 6: ENTRANTES, ENSALADAS, SOPAS, CREMAS, QUICHES, TOSTADAS
    # =========================================================================
    if (Test-AnyPattern $title @('\bensalada(s)?\b','\bfattoush\b','\bcoleslaw\b','\bpanzanella\b','\bcaprese\b','\bwaldorf\b','\bnicoise\b','\bcesar\b')) {
        if ($title -match '\bensalada de fruta(s)?\b' -or $title -match '\bmacedonia\b') {
            return "Fruta Fresca y Asada"
        }
        return "Ensaladas"
    }
    if (Test-AnyPattern $title @('\bsopa(s)?\b','\bcaldo(s)?\b','\bconsome\b','\bpozole\b','\bminestrone\b','\bchowder\b','\bpho\b','\bramen\b','\bborscht\b','\bgumbo\b','\bribollita\b','\bbouillabaisse\b','\blaksa\b','\bmiso\b')) {
        $isMisoGlaze = ($title -match '\bmiso\b') -and (Test-AnyPattern $title @('\bsalsa\b','\bglaseado\b','\bmarinado\b','\bsalmon\b','\bpollo\b','\bberenjena\b','\bensalada\b','\baderezo\b','\bcerdo\b','\bpescado\b','\bverdura\b'))
        if (-not $isMisoGlaze) {
            return "Sopas y Caldos"
        }
    }
    if (Test-AnyPattern $title @('\bgazpacho\b','\bsalmorejo\b','\bvichyssoise\b','\bbisque\b','^pure de\b','\bpure de\b','^crema de\b')) {
        if ($title -match '\bpatata(s)?\b' -or $title -match '\bpapa(s)?\b' -or $title -match '\bcamote\b' -or $title -match '\bboniato\b') {
            return "Patatas y Tubérculos"
        }
        if (-not $isStrictDessert -and -not (Test-AnyPattern $title @('\bchocolate\b','\bvainilla\b','\bframbuesa\b','\bfresa\b','\blimon\b','\bmango\b','\bcaramelo\b','\bcafe\b','\bhelado\b','\bpastel\b','\btarta\b'))) {
            return "Purés y Cremas de Verduras"
        }
    }
    if (Test-AnyPattern $title @('\bquiche(s)?\b','\bempanada(s)?\b','\bempanadilla(s)?\b','\bsamosa(s)?\b','\bspanakopita\b','\bvol-au-vent\b','\bhojaldre de\b','\bstrudel de\b','\bpastel de carne\b','\bpot pie\b','\bpotpies?\b','\brollito(s)? de primavera\b','\btriangulo(s)? de filo\b','\bbriouat\b')) {
        return "Quiches, Empanadas y Tartas Saladas"
    }
    if (Test-AnyPattern $title @('\bbruschetta(s)?\b','\bcrostini(s)?\b','\bcanape(s)?\b','\bmontadito(s)?\b','^tostada(s)?\b','\btostada(s)? de\b','\btostada(s)? con\b','\bpan tostado\b')) {
        if (-not (Test-AnyPattern $title @('\btostada(s)? francesa(s)?\b','\bensalada\b','\bsopa\b'))) {
            return "Tostadas, Bruschettas y Canapés"
        }
    }
    if (Test-AnyPattern $title @('\bcracker(s)?\b','\bcraker(s)?\b','\bgalletas saladas\b')) {
        return "Quesos y Aperitivos"
    }

    # =========================================================================
    # NIVEL 7: COMIDA CALLEJERA Y MUNDO
    # =========================================================================
    if (Test-AnyPattern $title @('\btaco(s)?\b','\bfajita(s)?\b','\bburrito(s)?\b','\benchilada(s)?\b','\bquesadilla(s)?\b','\bnachos\b','\bchilaquiles\b','\btamal(es)?\b','\btostadas mexicanas\b','\btotopos\b','\bcarnitas\b','\bflautas\b','\bsopes\b')) {
        return "Tacos, Fajitas y Cocina Mexicana"
    }
    if (Test-AnyPattern $title @('\bhamburguesa(s)?\b','\bburger(s)?\b','\bcheeseburger(s)?\b','\bslider(s)?\b')) {
        return "Hamburguesas"
    }
    if (Test-AnyPattern $title @('\bsandwich(es)?\b','\bbocadillo(s)?\b','\bpanini(s)?\b','\bwrap(s)?\b','\bemparedado(s)?\b','\bpita de\b','\bhot dog\b','\bperrito(s)? caliente(s)?\b','\bsub de\b','\bbanh mi\b','\bpo''?boy\b','\bclub\b','\bqueso a la parrilla\b','\bgrilled cheese\b','\bsobre chapata\b','\ben baguette\b','\ben pan de\b')) {
        return "Sándwiches y Bocadillos"
    }
    if (Test-AnyPattern $title @('\bpizza(s)?\b','\bcalzone(s)?\b','\bflatbread\b','\bpan plano\b','\blahmacun\b')) {
        return "Pizza y Panes Planos"
    }

    # =========================================================================
    # NIVEL 8: PASTAS, FIDEOS ASIÁTICOS, ARROCES, RISOTTO, CEREALES
    # =========================================================================
    if (Test-AnyPattern $title @('\brisotto(s)?\b')) {
        return "Risotto"
    }
    if (Test-AnyPattern $title @('\bfideo(s)?\b','\bnoodle(s)?\b','\bpad thai\b','\bsoba\b','\budon\b','\bchow mein\b','\blo mein\b','\bwok\b','\bgyoza(s)?\b','\bdumpling(s)?\b','\bpegatinas de olla\b','\bcalcomanias de\b','\bpotsticker(s)?\b','\bdim sum\b','\bteriyaki\b','\bbibimbap\b','\bspring roll\b','\brollitos de verano\b','\benvolturas de lechuga\b','\benvoltorios de nori\b','\bmandu\b')) {
        return "Fideos y Salteados Asiáticos"
    }
    if (Test-AnyPattern $title @('\bespagueti(s)?\b','\bspaghetti\b','\btallarin(es)?\b','\blinguine\b','\bfettuccine\b','\btagliatelle\b','\bbucatini\b','\bpappardelle\b','\bangel hair\b','\bcapellini\b','\bvermicelli\b')) {
        return "Espaguetis y Pasta Larga"
    }
    if (Test-AnyPattern $title @('\bmacarron(es)?\b','\bpenne\b','\bfusilli\b','\brigatoni\b','\borzo\b','\blasana\b','\blasagna\b','\bravioli(s)?\b','\btortellini\b','\bsorrentino(s)?\b','\bgnocchi\b','\bnoqui(s)?\b','\bcanelon(es)?\b','\bpasta\b','\bfideua\b','\borecchiette\b','\bfarfalle\b','\bmac and cheese\b','\bziti\b','\bcavatappi\b','\bmanicotti\b')) {
        return "Pasta Corta y al Horno"
    }
    if (Test-AnyPattern $title @('\bpaella\b','\bjambalaya\b','\bpilaf\b','\bbiryani\b','\barroz\b','\bfried rice\b')) {
        if (-not (Test-AnyPattern $title @('\barroz con leche\b','\bpudin de arroz\b','\bvinagre de arroz\b','\bfideos de arroz\b','\bpapel de arroz\b'))) {
            return "Arroces y Paellas"
        }
    }
    if (Test-AnyPattern $title @('\bquinua\b','\bquinoa\b','\bcuscus\b','\bcouscous\b','\bpolenta\b','\bbulgur\b','\bfarro\b','\bcebada\b','\btabule\b','\bmijo\b','\btrigo sarraceno\b','\bsemola\b','\bgrits\b','\bfreekeh\b','\bkasha\b')) {
        return "Cereales y Semillas"
    }

    # =========================================================================
    # NIVEL 9: PESCADOS Y MARISCOS
    # =========================================================================
    if (Test-AnyPattern $title @('\bpulpo\b','\bcalamar(es)?\b','\bsepia\b','\bchipiron(es)?\b','\bceviche\b','\bcebiche\b','\bsushi\b','\bsashimi\b','\btartar\b','\btartare\b','\bpoke\b','\btiradito\b','\bcrudo de\b','\bcarpaccio\b')) {
        if (-not (Test-AnyPattern $title @('\bternera\b','\bres\b','\bremolacha\b','\bcalabacin\b','\bmelon\b','\bpina\b','\bfruta\b','\bfresa\b','\bpera\b','\bmanzana\b','\bnaranja\b','\bsandia\b'))) {
            return "Pulpo, Calamar y Crudos"
        }
    }
    if (Test-AnyPattern $title @('\bsalmon\b')) { return "Salmón" }
    if (Test-AnyPattern $title @('\batun\b','\bbonito\b','\btuna\b','\btataki\b')) { return "Atún" }
    if (Test-AnyPattern $title @('\bcamaron(es)?\b','\bgamba(s)?\b','\blangostino(s)?\b','\bshrimp\b','\bprawn(s)?\b')) { return "Camarones y Gambas" }
    if (Test-AnyPattern $title @('\blangosta(s)?\b','\bbogavante\b','\bcangrejo(s)?\b','\blobster\b','\bcrab\b','\bmarisco(s)?\b')) { return "Langosta, Cangrejo y Mariscos" }
    if (Test-AnyPattern $title @('\bmejillon(es)?\b','\balmeja(s)?\b','\bvieira(s)?\b','\bostra(s)?\b','\bberberecho(s)?\b','\bnavaja(s)?\b','\bzamburina(s)?\b','\bscallop(s)?\b')) { return "Mejillones, Almejas y Vieiras" }
    if (Test-AnyPattern $title @('\bsardina(s)?\b','\bboqueron(es)?\b','\bcaballa\b','\bjurel\b','\btrucha(s)?\b','\banchoa(s)?\b','\barenque\b','\bpescado azul\b')) { return "Pescado Azul y Sardinas" }
    if (Test-AnyPattern $title @('\bbacalao\b','\bmerluza\b','\blubina\b','\bdorada\b','\btilapia\b','\bhalibut\b','\bfletan\b','\bmahi\b','\blenguado\b','\brodaballo\b','\bcorvina\b','\bpargo\b','\bpez espada\b','\brape\b','\bbagre\b','\bpescado\b','\bcod\b','\bsnapper\b','\bsea bass\b')) { return "Pescado Blanco y Bacalao" }

    # =========================================================================
    # NIVEL 10: AVES Y CARNES
    # =========================================================================
    if (Test-AnyPattern $title @('\bcostilla(s)?\b','\bcostillar\b','\bribs\b')) { return "Costillas" }
    if (Test-AnyPattern $title @('\bpavo\b','\bturkey\b')) { return "Pavo" }
    if (Test-AnyPattern $title @('\bpato\b','\bduck\b','\bmagret\b','\bcodorniz\b','\bcodornices\b','\bfaisan\b','\bperdiz\b','\bpicanton\b','\bgallina de cornualles\b','\bfoie\b')) { return "Pato y Otras Aves" }
    if (Test-AnyPattern $title @('\bpollo\b','\bchicken\b','\balitas\b','\bpechuga(s)?\b','\bmuslo(s)?\b')) {
        if (Test-AnyPattern $title @('\bguisado\b','\bguiso\b','\bestofado\b','\bcurry\b','\btikka\b','\bmasala\b','\ben salsa\b','\bcon salsa\b','\bfrito\b','\bfrita(s)?\b','\bcazuela\b','\bfricase\b','\bcoq au vin\b','\bmole\b','\bbraseado\b','\badobo\b','\bal vino\b','\bal curry\b','\bcacciatore\b','\bmarsala\b','\bpiccata\b','\bparmesana\b','\ba la crema\b')) {
            return "Guisos y Pollo en Salsa"
        }
        return "Pollo Asado y a la Parrilla"
    }
    if (Test-AnyPattern $title @('\bcordero\b','\blamb\b','\blechal\b')) { return "Cordero" }
    if (Test-AnyPattern $title @('\bsalchicha(s)?\b','\bchorizo(s)?\b','\blonganiza\b','\bbratwurst\b','\bandouille\b','\bmorcilla\b','\bkielbasa\b','\bfrankfurt\b')) { return "Salchichas y Embutidos" }
    if (Test-AnyPattern $title @('\bestofado\b','\bguiso\b','\bstew\b','\bbourguignon\b','\bosobuco\b','\bosso buco\b','\brabo de toro\b','\bchili con carne\b','\bchili de\b','\balbondiga(s)?\b','\bmeatball(s)?\b','\bbraseado\b','\bbraseada\b','\bcarne guisada\b','\bcarne picada\b','\bcarne molida\b','\bcurry de\b','\bropa vieja\b','\bgoulash\b','\bstroganoff\b','\bpot roast\b','\bbrisket\b','\bpecho de res\b','\bpecho de ternera\b')) {
        if (Test-AnyPattern $title @('\bverdura\b','\blenteja\b','\bgarbanzo\b','\bfrijol\b','\bvegetariano\b','\bvegano\b','\btofu\b','\bcalabaza\b','\bcoliflor\b')) {
            return "Legumbres y Potajes"
        }
        return "Estofados y Guisos de Carne"
    }
    if (Test-AnyPattern $title @('\bcerdo\b','\bpuerco\b','\bpork\b','\bchuleta(s)?\b','\bcochinita\b','\bpernil\b','\bjamon\b','\bprosciutto\b','\bpanceta\b','\btocino\b','\bbacon\b','\btorrezno\b','\bchicharron\b','\blomo de cerdo\b')) {
        if ($title -match '\bchuleta(s)? de cordero\b') { return "Cordero" }
        if ($title -match '\bchuleta(s)? de ternera\b') { return "Bistec, Filetes y Solomillo" }
        return "Cerdo y Chuletas"
    }
    if (Test-AnyPattern $title @('\bbistec\b','\bsolomillo\b','\bentrecot\b','\bsteak\b','\bfilete(s)?\b','\blomo de res\b','\bchuleton\b','\broast beef\b','\bcarne de res\b','\bternera\b','\bvacuno\b','\bfalda\b','\bchurrasco\b','\bpicanha\b','\bribeye\b','\bsirloin\b','\bflank\b','\bcarne asada\b','\bcarne a la\b','\bvenado\b','\bconejo\b','\bhigado\b')) {
        return "Bistec, Filetes y Solomillo"
    }

    # =========================================================================
    # NIVEL 11: LEGUMBRES, VERDURAS, QUESOS Y FRUTAS
    # =========================================================================
    if (Test-AnyPattern $title @('\blenteja(s)?\b','\bgarbanzo(s)?\b','\bfalafel\b','\bfrijol(es)?\b','\bjudia(s)? blancas?\b','\bjudia(s)? pintas?\b','\bjudia(s)? negras?\b','\bjudia(s)? rojas?\b','\balubia(s)?\b','\bfabada\b','\bpochas\b','\bhabas\b','\bguisante(s)?\b','\bchicharo(s)?\b','\bedamame\b','\bdal\b','\bdahl\b','\bchili\b')) {
        return "Legumbres y Potajes"
    }
    if (Test-AnyPattern $title @('\bpatata(s)?\b','\bpapa(s)?\b','\bcamote(s)?\b','\bboniato(s)?\b','\bbatata(s)?\b','\byuca\b','\bhash brown\b','\blatke(s)?\b','\brosti\b','\bdauphinoise\b','\bgratin de papa\b')) {
        return "Patatas y Tubérculos"
    }
    if (Test-AnyPattern $title @('\bseta(s)?\b','\bchampinon(es)?\b','\bhongo(s)?\b','\bportobello\b','\bboletus\b','\bshiitake\b','\bchanterelle\b','\brebozuelo\b','\bporcini\b','\bcolmenilla\b')) {
        return "Setas y Champiñones"
    }
    if (Test-AnyPattern $title @('\btomate(s)?\b','\bjitomate(s)?\b','\bpimiento(s)?\b','\bberenjena(s)?\b','\bpisto\b','\bratatouille\b','\bcaponata\b','\bscalivada\b','\bescalivada\b')) {
        return "Tomates, Pimientos y Berenjenas"
    }
    if (Test-AnyPattern $title @('\bcalabaza(s)?\b','\bcalabacin(es)?\b','\bzucchini\b','\bmaiz\b','\belote(s)?\b','\bmazorca(s)?\b','\besquites\b','\bchayote\b')) {
        return "Calabaza, Calabacín y Maíz"
    }
    if (Test-AnyPattern $title @('\bverdura(s)?\b','\bvegetal(es)?\b','\besparrago(s)?\b','\bbrocoli\b','\bcoliflor\b','\bzanahoria(s)?\b','\bespinaca(s)?\b','\bcol rizada\b','\bkale\b','\bacelga(s)?\b','\bcol(es)? de bruselas\b','\brepollo\b','\bcol\b','\balcachofa(s)?\b','\bjudia(s)? verdes?\b','\bejot(e|es)\b','\bremolacha(s)?\b','\bbetabel\b','\bhinojo\b','\bapio\b','\bpuerro(s)?\b','\bcebolla(s)?\b','\bchalote(s)?\b','\bchirivia(s)?\b','\bnabo(s)?\b','\brabano(s)?\b','\bpepino(s)?\b','\baguacate(s)?\b','\bpalta\b','\btofu\b','\bseitan\b','\btempeh\b','\bguarnicion\b','\brelleno de\b')) {
        return "Verduras Asadas y Guarniciones"
    }
    if (Test-AnyPattern $title @('\bqueso(s)?\b','\bfondue\b','\braclette\b','\bcamembert\b','\bbrie\b','\bburrata\b','\bmozzarella\b','\bhalloumi\b','\bfeta\b','\bricotta\b','\bricota\b','\bpalomitas\b','\bnueces\b','\balmendras\b','\bcacahuetes?\b','\bpistachos?\b','\bavellanas?\b','\bfrutos secos\b','\baceitunas\b','\bchips de\b','\baperitivo\b','\btapa(s)?\b','\bsnack(s)?\b','\bpretzel\b')) {
        return "Quesos y Aperitivos"
    }
    if (Test-AnyPattern $title @('\bfruta(s)?\b','\bmanzana(s)?\b','\bpera(s)?\b','\bmelocoton(es)?\b','\bdurazno(s)?\b','\bcereza(s)?\b','\bfresa(s)?\b','\bframbuesa(s)?\b','\barandano(s)?\b','\bmora(s)?\b','\bciruela(s)?\b','\bhigo(s)?\b','\balbaricoque(s)?\b','\bnectarina(s)?\b','\bmango(s)?\b','\bpina\b','\bmelon\b','\bsandia\b','\bplatano(s)?\b','\bbanana(s)?\b','\buva(s)?\b','\bgranada\b','\bpomelo\b','\btoronja\b','\bnaranja(s)?\b','\bclementina\b','\bmandarina\b','\blimon(es)?\b','\bruibarbo\b','\bkiwi\b','\bmaracuya\b','\bcoco\b')) {
        return "Fruta Fresca y Asada"
    }

    # =========================================================================
    # NIVEL 12: FALLBACK INTELIGENTE CON ETIQUETAS EPICURIOUS + DESCRIPCIÓN
    # =========================================================================
    if ($tags -match '\bcoctel\b') { return "Cócteles con Alcohol" }
    if ($tags -match '\b(bebida|sin alcohol|ponche|zumo)\b') { return "Bebidas sin Alcohol" }
    if ($tags -match '\bensalada\b') { return "Ensaladas" }
    if ($tags -match '\b(sopa|caldo)\b') { return "Sopas y Caldos" }
    if ($tags -match '\b(salsa|condimento)\b' -and -not $isStrictDessert) { return "Salsas y Mojos" }
    if ($tags -match '\b(vinagreta|aderezo)\b') { return "Vinagretas y Aderezos" }
    if ($tags -match '\bpostre\b') {
        if ($desc -match '\bchocolate\b' -or $ingr -match '\bchocolate\b') { return "Chocolate, Bombones y Dulces" }
        if ($desc -match '\bhelado\b|\bsorbete\b') { return "Helados y Sorbetes" }
        if ($desc -match '\bgalleta\b') { return "Galletas y Pastas" }
        if ($desc -match '\btarta\b|\bpastel\b|\bbizcocho\b') { return "Pasteles y Bizcochos" }
        if ($desc -match '\bflan\b|\bpudin\b|\bmousse\b|\bcrema\b') { return "Flanes, Pudines y Mousses" }
        if ($tags -match '\bfruta\b') { return "Fruta Fresca y Asada" }
        return "Pasteles y Bizcochos"
    }
    if ($tags -match '\b(desayuno|brunch)\b') { return "Desayunos y Granola" }
    if ($tags -match '\b(pan|hornear)\b') { return "Pan Casero y Focaccia" }
    if ($tags -match '\b(aperitivo|fiesta|bocadillo|entrante)\b') { return "Quesos y Aperitivos" }
    if ($tags -match '\bpasta\b') { return "Pasta Corta y al Horno" }
    if ($tags -match '\barroz\b') { return "Arroces y Paellas" }
    if ($tags -match '\b(pollo|ave)\b') { return "Pollo Asado y a la Parrilla" }
    if ($tags -match '\bpavo\b') { return "Pavo" }
    if ($tags -match '\bpato\b') { return "Pato y Otras Aves" }
    if ($tags -match '\bcordero\b') { return "Cordero" }
    if ($tags -match '\bcerdo\b') { return "Cerdo y Chuletas" }
    if ($tags -match '\b(carne de res|ternera|carne)\b') { return "Bistec, Filetes y Solomillo" }
    if ($tags -match '\b(marisco|camaron|langosta|cangrejo)\b') { return "Langosta, Cangrejo y Mariscos" }
    if ($tags -match '\bpescado\b') { return "Pescado Blanco y Bacalao" }
    if ($tags -match '\b(frijol|legumbre|lenteja|garbanzo)\b') { return "Legumbres y Potajes" }
    if ($tags -match '\b(patata|papa)\b') { return "Patatas y Tubérculos" }
    if ($tags -match '\b(verdura|guarnicion|vegetariano|vegano)\b') { return "Verduras Asadas y Guarniciones" }
    if ($tags -match '\bhuevo\b') { return "Huevos y Tortillas" }
    if ($tags -match '\bqueso\b') { return "Quesos y Aperitivos" }

    return "Otros Platos"
}

$recipes = Get-Content -Raw -Encoding UTF8 $recipesPath | ConvertFrom-Json

$counts = @{}
$samples = @{}
foreach ($c in $taxonomy) {
    $counts[$c.name] = 0
    $samples[$c.name] = New-Object System.Collections.ArrayList
}

foreach ($r in $recipes) {
    $cat = Classify-Recipe $r
    $r.Category = $cat
    $r.Imagen   = $imgByCat[$cat]
    $counts[$cat]++
    if ($samples[$cat].Count -lt 5) {
        [void]$samples[$cat].Add("[$($r.id)] $($r.Titulo)")
    }
}

Write-Output "=== RESULTADO RECLASIFICACION ($($taxonomy.Count) categorias / $($recipes.Count) recetas) ==="
$zeroCount = 0
foreach ($c in $taxonomy) {
    $cnt = $counts[$c.name]
    if ($cnt -eq 0) { $zeroCount++ }
    Write-Output ("{0,2}. {1,-40} : {2,4} | {3}" -f $c.id, $c.name, $cnt, $c.imagePath)
}
Write-Output ""
Write-Output "Categorias con 0 recetas: $zeroCount"
Write-Output "Recetas en 'Otros Platos': $($counts['Otros Platos']) ($([math]::Round(100*$counts['Otros Platos']/$recipes.Count,2))%)"

if ($ShowSamples) {
    Write-Output ""
    Write-Output "=== MUESTRAS POR CATEGORIA ==="
    foreach ($c in $taxonomy) {
        Write-Output "--- $($c.name) ($($counts[$c.name])) ---"
        foreach ($s in $samples[$c.name]) { Write-Output "  $s" }
    }
}

if (-not $DryRun) {
    $utf8NoBom = New-Object System.Text.UTF8Encoding($false)

    $catOut = $taxonomy | ForEach-Object {
        [ordered]@{ id = $_.id; name = $_.name; imagePath = $_.imagePath }
    }
    $catJson = $catOut | ConvertTo-Json -Depth 4
    [System.IO.File]::WriteAllText($categoriesPath, $catJson, $utf8NoBom)

    $recJson = $recipes | ConvertTo-Json -Depth 5
    [System.IO.File]::WriteAllText($recipesPath, $recJson, $utf8NoBom)

    Write-Output ""
    Write-Output "ESCRITO CORRECTAMENTE: categorias.json y recetas.json"
}
