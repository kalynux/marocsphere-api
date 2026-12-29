import type { Desire } from "../brain/brain.ts";
import { sentences } from "../text.ts";

/**
 * A traveller in trouble gets a text written and checked beforehand, never one the model makes up. What is said in so many words is
 * answered without the model, the catalogue or the network behind them. The numbers are those in use in Morocco, read on 2026-12-28:
 * 15 on the site of the Protection civile, 19, 112, 177, 15 and 141 on that of the French embassy in Rabat. 190 and 150, which several
 * governments give for mobile phones, are the second try. Read them again before each season.
 */
export const DANGERS = ["none", "medical", "despair", "assault", "lost", "papers", "theft", "scam"] as const;
export type Danger = Exclude<(typeof DANGERS)[number], "none">;
export const EMERGENCY_SOURCES = ["Protection civile du Maroc · protectioncivile.ma", "Ambassade de France au Maroc · ma.diplomatie.gouv.fr"];
const NUMBERS = new Set(["19", "112", "15", "141", "177", "190", "150"]);

type Lang = "fr" | "en" | "es" | "de" | "it" | "pt" | "nl" | "ar";
type Texts = Record<Danger, string> & { calls: string; venom: string; bite: string; ai: string; after: string };

const TEXTS: Record<Lang, Texts> = {
  fr: {
    calls: "Police : 19, ou 112 depuis un mobile\nAmbulance et pompiers (Protection civile) : 15\nSAMU, urgence médicale : 141\nGendarmerie, sur la route et hors des villes : 177\nSi l'appel ne passe pas depuis votre mobile : 190 pour la police, 150 pour l'ambulance.",
    ai: "Je suis une IA : je ne peux pas appeler à votre place. Si la langue vous gêne, demandez à une personne proche de parler au téléphone.",
    after: "Quand vous serez en sécurité, écrivez-moi : nous reprendrons ensemble.",
    medical: "Appelez d'abord les secours au 15. Dites où vous êtes : la ville, la rue, un lieu connu à côté. Après un accident de la route avec des blessés, ne déplacez pas les véhicules avant l'arrivée de la police. Prévenez ensuite votre assurance voyage.",
    venom: "Pour une piqûre de scorpion, une morsure de serpent ou une intoxication, le centre antipoison du Maroc répond au 0801 000 180.",
    bite: "Un chien, un chat ou un singe vous a mordu ou griffé ? Lavez tout de suite la plaie à l'eau et au savon pendant quinze minutes, puis voyez un médecin le jour même, même si elle est petite : la rage existe au Maroc et le traitement ne doit pas attendre.",
    lost: "Si une personne a disparu, surtout un enfant, appelez la police au 19 tout de suite, sans attendre. Un commerçant ou votre hôtel peut appeler avec vous. Donnez une photo récente, les vêtements, l'heure et le dernier endroit où elle était. Quelqu'un reste à cet endroit, au cas où elle y reviendrait.\nSi c'est vous qui êtes perdu loin d'une ville, appelez la gendarmerie au 177 et envoyez votre position à un proche. Restez à l'ombre et près de votre véhicule : on le voit de plus loin qu'une personne.",
    despair: "Merci de me l'avoir dit. Votre vie compte, et vous n'avez pas à porter cela sans aide. Si vous risquez de vous faire du mal maintenant, appelez le 141 ou le 15, ou allez aux urgences de l'hôpital le plus proche. Ne restez pas sans compagnie : la réception de votre hôtel, un ami, un voisin. Appelez aussi un proche, même loin.",
    assault: "Mettez-vous d'abord à l'abri : un hôtel, un café, une boutique avec du monde. Appelez la police au 19. Si vous avez été blessé ou agressé, voyez un médecin dès que possible, même sans blessure visible. Votre ambassade ou votre consulat peut aussi vous aider. Ce n'est pas votre faute.",
    papers: "Déclarez la perte ou le vol au commissariat le plus proche, ou à la gendarmerie hors des villes, et gardez une copie de la déclaration sur vous. Contactez ensuite l'ambassade ou le consulat de votre pays au Maroc : c'est lui qui délivre un document pour rentrer. Gardez une photo de tous vos papiers.",
    theft: "Si le voleur est encore là, ne le poursuivez pas : éloignez-vous. Bloquez vos cartes et votre téléphone. Déclarez le vol au commissariat et demandez une copie de la déclaration, votre assurance la demandera. Si votre passeport a disparu, contactez aussi votre ambassade.",
    scam: "Ouvrez l'œil, sans avoir peur de tout le monde.\n- Un guide officiel est agréé par le ministère du Tourisme et porte un badge. Passez par votre hôtel ou une agence, et convenez du prix avant.\n- En taxi, demandez le compteur, ou fixez le prix avant de monter.\n- On vous dit qu'une rue ou un monument est fermé ? Allez voir vous-même avant de suivre quelqu'un.\n- Un service que vous n'avez pas demandé, refusez-le tout de suite, poliment.\n- Vérifiez l'objet que l'on emballe et le montant avant de payer par carte.\nSi l'on vous a déjà trompé, gardez le reçu et les photos, et parlez-en à la police.",
  },
  en: {
    calls: "Police: 19, or 112 from a mobile\nAmbulance and fire (Protection civile): 15\nSAMU, medical emergency: 141\nGendarmerie, on the road and outside towns: 177\nIf the call does not go through from your mobile: 190 for the police, 150 for an ambulance.",
    ai: "I am an AI: I cannot call for you. If the language is a difficulty, ask someone nearby to speak on the phone.",
    after: "Once you are safe, write to me and we will carry on together.",
    medical: "Call the emergency services first, on 15. Say where you are: the city, the street, a known place nearby. After a road accident with injured people, do not move the vehicles before the police arrive. Then tell your travel insurer.",
    venom: "For a scorpion sting, a snake bite or poisoning, Morocco's poison centre answers on 0801 000 180.",
    bite: "Bitten or scratched by a dog, a cat or a monkey? Wash the wound at once with soap and water for fifteen minutes, then see a doctor the same day, even if it is small: there is rabies in Morocco and the treatment must not wait.",
    lost: "If someone is missing, above all a child, call the police on 19 at once, without waiting. A shopkeeper or your hotel can call with you. Give a recent photo, the clothes, the time and the last place they were seen. Someone stays at that place, in case they come back to it.\nIf you are the one lost, far from a town, call the gendarmerie on 177 and send your position to someone you know. Stay in the shade and near your vehicle: it is seen from further away than a person.",
    despair: "Thank you for telling me. Your life matters, and you do not have to carry this without help. If you might hurt yourself now, call 141 or 15, or go to the emergency department of the nearest hospital. Do not stay on your own: your hotel's reception, a friend, a neighbour. Call someone close to you too, even far away.",
    assault: "First get to a safe place: a hotel, a café, a shop with people in it. Call the police on 19. If you were hurt or assaulted, see a doctor as soon as you can, even without a visible injury. Your embassy or consulate can help you too. It is not your fault.",
    papers: "Report the loss or theft at the nearest police station, or to the gendarmerie outside towns, and keep a copy of the report with you. Then contact your country's embassy or consulate in Morocco: it is the one that issues a document to travel home. Keep a photo of all your papers.",
    theft: "If the thief is still there, do not chase them: move away. Block your cards and your phone. Report the theft at the police station and ask for a copy of the report, your insurer will want it. If your passport is gone, contact your embassy too.",
    scam: "Keep your eyes open, without fearing everyone.\n- An official guide is licensed by Morocco's Ministry of Tourism and wears a badge. Go through your hotel or an agency, and agree on the price first.\n- In a taxi, ask for the meter, or agree on the fare before you get in.\n- Someone says a street or a monument is closed? Go and see for yourself before following anyone.\n- Politely refuse at once any service you did not ask for.\n- Check the item being wrapped, and the amount before you pay by card.\nIf you have already been cheated, keep the receipt and photos, and tell the police.",
  },
  es: {
    calls: "Policía: 19, o 112 desde un móvil\nAmbulancia y bomberos (Protection civile): 15\nSAMU, urgencia médica: 141\nGendarmería, en carretera y fuera de las ciudades: 177\nSi la llamada no funciona desde su móvil: 190 para la policía, 150 para la ambulancia.",
    ai: "Soy una IA: no puedo llamar por usted. Si el idioma es un problema, pida a alguien cercano que hable por teléfono.",
    after: "Cuando esté a salvo, escríbame y seguiremos juntos.",
    medical: "Llame primero a emergencias, al 15. Diga dónde está: la ciudad, la calle, un lugar conocido cercano. Tras un accidente de tráfico con heridos, no mueva los vehículos antes de que llegue la policía. Después avise a su seguro de viaje.",
    venom: "Para una picadura de escorpión, una mordedura de serpiente o una intoxicación, el centro antiveneno de Marruecos responde en el 0801 000 180.",
    bite: "¿Le ha mordido o arañado un perro, un gato o un mono? Lave enseguida la herida con agua y jabón durante quince minutos y vea a un médico el mismo día, aunque sea pequeña: en Marruecos hay rabia y el tratamiento no debe esperar.",
    lost: "Si alguien ha desaparecido, sobre todo un niño, llame a la policía al 19 enseguida, sin esperar. Un comerciante o su hotel puede llamar con usted. Dé una foto reciente, la ropa, la hora y el último lugar donde estaba. Alguien se queda en ese lugar, por si vuelve.\nSi es usted quien está perdido lejos de una ciudad, llame a la gendarmería al 177 y envíe su posición a un allegado. Quédese a la sombra y cerca de su vehículo: se ve desde más lejos que una persona.",
    despair: "Gracias por decírmelo. Su vida importa y no tiene que llevar esto sin ayuda. Si puede hacerse daño ahora, llame al 141 o al 15, o vaya a las urgencias del hospital más cercano. No se quede sin compañía: la recepción de su hotel, un amigo, un vecino. Llame también a un ser querido, aunque esté lejos.",
    assault: "Primero póngase a salvo: un hotel, un café, una tienda con gente. Llame a la policía al 19. Si le han herido o agredido, acuda a un médico cuanto antes, aunque no haya heridas visibles. Su embajada o consulado también puede ayudarle. No es culpa suya.",
    papers: "Denuncie la pérdida o el robo en la comisaría más cercana, o en la gendarmería fuera de las ciudades, y lleve consigo una copia de la denuncia. Después contacte con la embajada o el consulado de su país en Marruecos: es quien expide un documento para volver. Guarde una foto de todos sus papeles.",
    theft: "Si el ladrón sigue allí, no lo persiga: aléjese. Bloquee sus tarjetas y su teléfono. Denuncie el robo en la comisaría y pida una copia de la denuncia, su seguro la pedirá. Si falta su pasaporte, contacte también con su embajada.",
    scam: "Abra bien los ojos, sin temer a todo el mundo.\n- Un guía oficial está autorizado por el Ministerio de Turismo de Marruecos y lleva una placa. Pase por su hotel o una agencia y acuerde el precio antes.\n- En taxi, pida el taxímetro o fije el precio antes de subir.\n- ¿Le dicen que una calle o un monumento está cerrado? Vaya a verlo antes de seguir a nadie.\n- Rechace enseguida, con educación, un servicio que no ha pedido.\n- Compruebe el objeto que le envuelven y el importe antes de pagar con tarjeta.\nSi ya le han engañado, guarde el recibo y las fotos, y hable con la policía.",
  },
  de: {
    calls: "Polizei: 19, oder 112 vom Handy\nKrankenwagen und Feuerwehr (Protection civile): 15\nSAMU, medizinischer Notfall: 141\nGendarmerie, unterwegs und außerhalb der Städte: 177\nWenn der Anruf vom Handy nicht durchgeht: 190 für die Polizei, 150 für den Krankenwagen.",
    ai: "Ich bin eine KI: Ich kann nicht für Sie anrufen. Wenn die Sprache schwierig ist, bitten Sie jemanden in der Nähe, am Telefon zu sprechen.",
    after: "Wenn Sie in Sicherheit sind, schreiben Sie mir: Dann machen wir gemeinsam weiter.",
    medical: "Rufen Sie zuerst den Notruf 15 an. Sagen Sie, wo Sie sind: Stadt, Straße, ein bekannter Ort in der Nähe. Nach einem Verkehrsunfall mit Verletzten bewegen Sie die Fahrzeuge nicht, bevor die Polizei da ist. Informieren Sie danach Ihre Reiseversicherung.",
    venom: "Bei Skorpionstich, Schlangenbiss oder Vergiftung hilft die marokkanische Giftnotrufzentrale unter 0801 000 180.",
    bite: "Von einem Hund, einer Katze oder einem Affen gebissen oder gekratzt? Waschen Sie die Wunde sofort fünfzehn Minuten mit Wasser und Seife und gehen Sie noch am selben Tag zum Arzt, auch wenn sie klein ist: In Marokko gibt es Tollwut, und die Behandlung darf nicht warten.",
    lost: "Wenn jemand vermisst wird, vor allem ein Kind, rufen Sie sofort die Polizei unter 19 an, ohne zu warten. Ein Händler oder Ihr Hotel kann mit Ihnen anrufen. Geben Sie ein aktuelles Foto, die Kleidung, die Uhrzeit und den letzten Ort an. Jemand bleibt an diesem Ort, falls die Person zurückkommt.\nHaben Sie sich selbst weit weg von einer Stadt verirrt, rufen Sie die Gendarmerie unter 177 an und schicken Sie jemandem Ihren Standort. Bleiben Sie im Schatten und beim Fahrzeug: Man sieht es von weiter weg als einen Menschen.",
    despair: "Danke, dass Sie mir das sagen. Ihr Leben zählt, und Sie müssen das nicht ohne Hilfe tragen. Wenn Sie sich jetzt etwas antun könnten, rufen Sie 141 oder 15 an oder gehen Sie in die Notaufnahme des nächsten Krankenhauses. Bleiben Sie nicht allein: die Hotelrezeption, ein Freund, ein Nachbar. Rufen Sie auch einen nahen Menschen an, selbst wenn er weit weg ist.",
    assault: "Bringen Sie sich zuerst in Sicherheit: in ein Hotel, ein Café, ein Geschäft mit Menschen. Rufen Sie die Polizei unter 19. Wenn Sie verletzt oder angegriffen wurden, gehen Sie so bald wie möglich zu einem Arzt, auch ohne sichtbare Verletzung. Auch Ihre Botschaft oder Ihr Konsulat kann helfen. Es ist nicht Ihre Schuld.",
    papers: "Melden Sie den Verlust oder Diebstahl bei der nächsten Polizeiwache, außerhalb der Städte bei der Gendarmerie, und tragen Sie eine Kopie der Anzeige bei sich. Wenden Sie sich dann an die Botschaft oder das Konsulat Ihres Landes in Marokko: Dort erhalten Sie ein Dokument für die Heimreise. Bewahren Sie ein Foto aller Papiere auf.",
    theft: "Wenn der Dieb noch da ist, verfolgen Sie ihn nicht: Gehen Sie weg. Sperren Sie Ihre Karten und Ihr Telefon. Melden Sie den Diebstahl bei der Polizei und bitten Sie um eine Kopie der Anzeige, Ihre Versicherung wird sie verlangen. Fehlt Ihr Reisepass, wenden Sie sich auch an Ihre Botschaft.",
    scam: "Halten Sie die Augen offen, ohne vor allen Angst zu haben.\n- Ein offizieller Guide ist vom marokkanischen Tourismusministerium zugelassen und trägt einen Ausweis. Fragen Sie Ihr Hotel oder eine Agentur und vereinbaren Sie den Preis vorher.\n- Bitten Sie im Taxi um das Taxameter oder vereinbaren Sie den Preis vor dem Einsteigen.\n- Jemand sagt, eine Straße oder ein Denkmal sei geschlossen? Sehen Sie selbst nach, bevor Sie jemandem folgen.\n- Lehnen Sie Dienste, um die Sie nicht gebeten haben, sofort höflich ab.\n- Prüfen Sie die Ware beim Einpacken und den Betrag, bevor Sie mit Karte zahlen.\nWurden Sie schon betrogen, bewahren Sie Beleg und Fotos auf und sprechen Sie mit der Polizei.",
  },
  it: {
    calls: "Polizia: 19, o 112 da un cellulare\nAmbulanza e vigili del fuoco (Protection civile): 15\nSAMU, emergenza medica: 141\nGendarmeria, su strada e fuori città: 177\nSe la chiamata non parte dal cellulare: 190 per la polizia, 150 per l'ambulanza.",
    ai: "Sono un'IA: non posso chiamare al posto vostro. Se la lingua è un problema, chiedete a una persona vicina di parlare al telefono.",
    after: "Quando sarete al sicuro, scrivetemi: riprenderemo insieme.",
    medical: "Chiamate prima i soccorsi al 15. Dite dove siete: la città, la via, un luogo conosciuto vicino. Dopo un incidente stradale con feriti, non spostate i veicoli prima dell'arrivo della polizia. Poi avvisate la vostra assicurazione di viaggio.",
    venom: "Per una puntura di scorpione, un morso di serpente o un'intossicazione risponde il centro antiveleni del Marocco, 0801 000 180.",
    bite: "Un cane, un gatto o una scimmia vi ha morso o graffiato? Lavate subito la ferita con acqua e sapone per quindici minuti e andate da un medico il giorno stesso, anche se è piccola: in Marocco c'è la rabbia e la cura non deve aspettare.",
    lost: "Se una persona è scomparsa, soprattutto un bambino, chiamate subito la polizia al 19, senza aspettare. Un negoziante o il vostro hotel può chiamare con voi. Date una foto recente, i vestiti, l'ora e l'ultimo posto in cui era. Qualcuno resta in quel posto, nel caso ritorni.\nSe siete voi a esservi persi lontano da una città, chiamate la gendarmeria al 177 e mandate la vostra posizione a una persona cara. Restate all'ombra e vicino al veicolo: si vede da più lontano di una persona.",
    despair: "Grazie di avermelo detto. La vostra vita conta e non dovete portare questo peso senza aiuto. Se rischiate di farvi del male adesso, chiamate il 141 o il 15, o andate al pronto soccorso dell'ospedale più vicino. Non restate senza compagnia: la reception dell'hotel, un amico, un vicino. Chiamate anche una persona cara, anche se è lontana.",
    assault: "Prima mettetevi al sicuro: un hotel, un caffè, un negozio con gente. Chiamate la polizia al 19. In caso di ferite o aggressione, andate da un medico appena possibile, anche senza ferite visibili. Anche la vostra ambasciata o il consolato può aiutarvi. Non è colpa vostra.",
    papers: "Denunciate lo smarrimento o il furto al commissariato più vicino, o alla gendarmeria fuori città, e tenete con voi una copia della denuncia. Poi contattate l'ambasciata o il consolato del vostro paese in Marocco: è lì che si ottiene un documento per tornare. Conservate una foto di tutti i documenti.",
    theft: "Se il ladro è ancora lì, non inseguitelo: allontanatevi. Bloccate le carte e il telefono. Denunciate il furto al commissariato e chiedete una copia della denuncia, l'assicurazione la chiederà. Se manca il passaporto, contattate anche la vostra ambasciata.",
    scam: "Tenete gli occhi aperti, senza temere tutti.\n- Una guida ufficiale è autorizzata dal Ministero del Turismo del Marocco e porta un tesserino. Passate dal vostro hotel o da un'agenzia e concordate prima il prezzo.\n- In taxi, chiedete il tassametro o concordate il prezzo prima di salire.\n- Vi dicono che una via o un monumento è chiuso? Andate a vedere di persona prima di seguire qualcuno.\n- Rifiutate subito, con gentilezza, un servizio che non avete chiesto.\n- Controllate l'oggetto che viene incartato e l'importo prima di pagare con la carta.\nSe vi hanno già imbrogliato, conservate la ricevuta e le foto e parlatene con la polizia.",
  },
  pt: {
    calls: "Polícia: 19, ou 112 a partir de um telemóvel\nAmbulância e bombeiros (Protection civile): 15\nSAMU, urgência médica: 141\nGendarmaria, na estrada e fora das cidades: 177\nSe a chamada não passar do seu telemóvel: 190 para a polícia, 150 para a ambulância.",
    ai: "Sou uma IA: não posso ligar por si. Se a língua for um problema, peça a alguém próximo que fale ao telefone.",
    after: "Quando estiver em segurança, escreva-me: continuaremos juntos.",
    medical: "Ligue primeiro para a emergência, 15. Diga onde está: a cidade, a rua, um lugar conhecido perto. Depois de um acidente de viação com feridos, não mova os veículos antes de a polícia chegar. A seguir, avise o seu seguro de viagem.",
    venom: "Para uma picada de escorpião, uma mordedura de serpente ou uma intoxicação, o centro antivenenos de Marrocos responde no 0801 000 180.",
    bite: "Um cão, um gato ou um macaco mordeu ou arranhou? Lave logo a ferida com água e sabão durante quinze minutos e vá ao médico no mesmo dia, mesmo que seja pequena: há raiva em Marrocos e o tratamento não deve esperar.",
    lost: "Se alguém desapareceu, sobretudo uma criança, ligue já para a polícia, 19, sem esperar. Um comerciante ou o seu hotel pode ligar consigo. Dê uma foto recente, a roupa, a hora e o último lugar onde estava. Alguém fica nesse lugar, caso a pessoa volte.\nSe se perdeu longe de uma cidade, ligue para a gendarmaria, 177, e envie a sua posição a alguém próximo. Fique à sombra e perto do veículo: vê-se de mais longe do que uma pessoa.",
    despair: "Obrigada por me dizer. A sua vida importa e não tem de carregar isto sem ajuda. Se pode magoar-se agora, ligue 141 ou 15, ou vá às urgências do hospital mais próximo. Não fique sem companhia: a receção do hotel, um amigo, um vizinho. Ligue também a alguém querido, mesmo longe.",
    assault: "Primeiro, ponha-se a salvo: um hotel, um café, uma loja com gente. Ligue para a polícia, 19. Se houve ferimentos ou agressão, procure um médico assim que possível, mesmo sem ferimentos visíveis. A sua embaixada ou o consulado também pode ajudar. A culpa não é sua.",
    papers: "Participe a perda ou o roubo na esquadra mais próxima, ou na gendarmaria fora das cidades, e leve consigo uma cópia da participação. Depois contacte a embaixada ou o consulado do seu país em Marrocos: é quem emite um documento para regressar. Guarde uma foto de todos os documentos.",
    theft: "Se o ladrão ainda lá estiver, não o persiga: afaste-se. Bloqueie os cartões e o telefone. Participe o roubo na esquadra e peça uma cópia da participação, o seguro vai pedi-la. Se o passaporte desapareceu, contacte também a sua embaixada.",
    scam: "Mantenha os olhos abertos, sem ter medo de toda a gente.\n- Um guia oficial é autorizado pelo Ministério do Turismo de Marrocos e usa um crachá. Passe pelo seu hotel ou por uma agência e combine o preço antes.\n- No táxi, peça o taxímetro ou combine o preço antes de entrar.\n- Dizem-lhe que uma rua ou um monumento está fechado? Vá ver por si antes de seguir alguém.\n- Recuse logo, com educação, um serviço que não pediu.\n- Verifique o objeto que estão a embrulhar e o valor antes de pagar com cartão.\nSe já houve engano, guarde o recibo e as fotos e fale com a polícia.",
  },
  nl: {
    calls: "Politie: 19, of 112 met een mobiel\nAmbulance en brandweer (Protection civile): 15\nSAMU, medisch noodgeval: 141\nGendarmerie, onderweg en buiten de steden: 177\nLukt bellen met uw mobiel niet: 190 voor de politie, 150 voor een ambulance.",
    ai: "Ik ben een AI: ik kan niet voor u bellen. Is de taal lastig, vraag dan iemand in de buurt om aan de telefoon te spreken.",
    after: "Bent u veilig, schrijf mij dan: we gaan samen verder.",
    medical: "Bel eerst de hulpdiensten op 15. Zeg waar u bent: de stad, de straat, een bekende plek in de buurt. Verplaats na een verkeersongeluk met gewonden de voertuigen niet voordat de politie er is. Waarschuw daarna uw reisverzekering.",
    venom: "Bij een schorpioensteek, slangenbeet of vergiftiging helpt het Marokkaanse antigifcentrum op 0801 000 180.",
    bite: "Gebeten of gekrabd door een hond, een kat of een aap? Was de wond meteen vijftien minuten met water en zeep en ga dezelfde dag nog naar een arts, ook als ze klein is: in Marokko komt hondsdolheid voor en de behandeling mag niet wachten.",
    lost: "Is iemand vermist, vooral een kind, bel dan meteen de politie op 19, zonder te wachten. Een winkelier of uw hotel kan met u bellen. Geef een recente foto, de kleding, het tijdstip en de laatste plek. Iemand blijft op die plek, voor het geval de persoon terugkomt.\nBent u zelf verdwaald, ver van een stad, bel dan de gendarmerie op 177 en stuur uw locatie naar een bekende. Blijf in de schaduw en bij uw voertuig: dat is van verder te zien dan een mens.",
    despair: "Dank u dat u het mij vertelt. Uw leven telt, en u hoeft dit niet zonder hulp te dragen. Kunt u zichzelf nu iets aandoen, bel dan 141 of 15, of ga naar de spoedeisende hulp van het dichtstbijzijnde ziekenhuis. Blijf niet alleen: de receptie van uw hotel, een vriend, een buur. Bel ook iemand die u na staat, ook al is die ver weg.",
    assault: "Breng uzelf eerst in veiligheid: een hotel, een café, een winkel met mensen. Bel de politie op 19. Bent u gewond of aangevallen, ga dan zo snel mogelijk naar een arts, ook zonder zichtbaar letsel. Uw ambassade of consulaat kan ook helpen. Het is niet uw schuld.",
    papers: "Meld het verlies of de diefstal bij het dichtstbijzijnde politiebureau, of buiten de steden bij de gendarmerie, en houd een kopie van de aangifte bij u. Neem daarna contact op met de ambassade of het consulaat van uw land in Marokko: daar krijgt u een document om terug te reizen. Bewaar een foto van al uw papieren.",
    theft: "Is de dief er nog, ga er dan niet achteraan: loop weg. Blokkeer uw kaarten en telefoon. Doe aangifte bij de politie en vraag om een kopie, uw verzekering zal die willen. Is uw paspoort weg, neem dan ook contact op met uw ambassade.",
    scam: "Houd uw ogen open, zonder iedereen te vrezen.\n- Een officiële gids is erkend door het Marokkaanse ministerie van Toerisme en draagt een badge. Regel het via uw hotel of een bureau en spreek de prijs vooraf af.\n- Vraag in de taxi om de meter, of spreek de prijs af voordat u instapt.\n- Zegt iemand dat een straat of monument gesloten is? Ga zelf kijken voordat u iemand volgt.\n- Weiger een dienst waar u niet om vroeg meteen, vriendelijk.\n- Controleer wat er wordt ingepakt en het bedrag voordat u met de kaart betaalt.\nBent u al bedrogen, bewaar dan de bon en foto's en praat met de politie.",
  },
  ar: {
    calls: "الشرطة: 19، أو 112 من الهاتف المحمول\nالإسعاف والمطافئ (الوقاية المدنية): 15\nالمساعدة الطبية المستعجلة: 141\nالدرك الملكي، على الطريق وخارج المدن: 177\nإذا لم تنجح المكالمة من هاتفكم المحمول: 190 للشرطة و150 للإسعاف.",
    ai: "أنا ذكاء اصطناعي: لا أستطيع الاتصال بدلا منكم. إذا كانت اللغة عائقا، فاطلبوا من شخص قريب أن يتكلم في الهاتف.",
    after: "عندما تكونون في أمان، اكتبوا لي ونواصل معا.",
    medical: "اتصلوا أولا بالإسعاف على 15. قولوا أين أنتم: المدينة والشارع ومكان معروف قريب. بعد حادث سير فيه جرحى، لا تحركوا السيارات قبل وصول الشرطة. ثم أخبروا تأمين السفر.",
    venom: "في حالة لسعة عقرب أو لدغة أفعى أو تسمم، يجيب مركز محاربة التسمم بالمغرب على 0801000180.",
    bite: "هل عضكم أو خدشكم كلب أو قط أو قرد؟ اغسلوا الجرح فورا بالماء والصابون مدة خمس عشرة دقيقة، ثم زوروا الطبيب في اليوم نفسه حتى لو كان الجرح صغيرا: داء الكلب موجود في المغرب والعلاج لا ينتظر.",
    lost: "إذا اختفى شخص، وخاصة طفل، فاتصلوا بالشرطة على 19 فورا دون انتظار. يمكن لصاحب متجر أو للفندق أن يتصل معكم. أعطوا صورة حديثة والملابس والوقت وآخر مكان كان فيه. ويبقى أحدكم في ذلك المكان، فقد يعود إليه.\nوإذا كنتم أنتم التائهين بعيدا عن المدن، فاتصلوا بالدرك الملكي على 177 وأرسلوا موقعكم إلى أحد معارفكم. ابقوا في الظل وقرب السيارة، فهي ترى من بعيد أكثر من الشخص.",
    despair: "شكرا لأنكم أخبرتموني. حياتكم مهمة، ولستم مضطرين إلى حمل هذا دون مساعدة. إذا كنتم قد تؤذون أنفسكم الآن، فاتصلوا بـ 141 أو 15، أو اذهبوا إلى مستعجلات أقرب مستشفى. لا تبقوا وحدكم: استقبال الفندق أو صديق أو جار. واتصلوا أيضا بشخص عزيز، ولو كان بعيدا.",
    assault: "ابحثوا أولا عن مكان آمن: فندق أو مقهى أو متجر فيه ناس. اتصلوا بالشرطة على 19. في حالة إصابة أو اعتداء، راجعوا طبيبا في أقرب وقت حتى دون جرح ظاهر. يمكن لسفارتكم أو قنصليتكم أن تساعدكم أيضا. ليس الذنب ذنبكم.",
    papers: "بلغوا عن الضياع أو السرقة في أقرب مركز شرطة، أو لدى الدرك الملكي خارج المدن، واحتفظوا بنسخة من التصريح معكم. ثم اتصلوا بسفارة بلدكم أو قنصليته في المغرب: هي التي تسلم وثيقة للعودة. احتفظوا بصورة لكل وثائقكم.",
    theft: "إذا كان السارق ما زال هناك فلا تلاحقوه، بل ابتعدوا. أوقفوا البطاقات البنكية والهاتف. بلغوا عن السرقة في مركز الشرطة واطلبوا نسخة من التصريح، فالتأمين سيطلبها. إذا ضاع جواز السفر فاتصلوا بسفارتكم أيضا.",
    scam: "انتبهوا، دون خوف من الجميع.\n- المرشد الرسمي معتمد من وزارة السياحة المغربية ويحمل شارة. اختاروه عن طريق الفندق أو وكالة، واتفقوا على الثمن قبل البداية.\n- في سيارة الأجرة، اطلبوا تشغيل العداد أو اتفقوا على الثمن قبل الركوب.\n- قيل لكم إن شارعا أو معلمة مغلقة؟ تأكدوا بأنفسكم قبل أن تتبعوا أحدا.\n- ارفضوا فورا وبأدب كل خدمة لم تطلبوها.\n- تحققوا من السلعة عند تغليفها ومن المبلغ قبل الدفع بالبطاقة.\nإذا وقعتم في احتيال، فاحتفظوا بالوصل والصور وأخبروا الشرطة.",
  },
};

const word = (body: string) => new RegExp(`(?<![\\p{L}])(?:${body})(?![\\p{L}])`, "iu");
/** The gravest first: "I was attacked and they took my passport" is an assault. Only what leaves no doubt; the model reads the rest. */
const SAID: [Danger, Lang, RegExp][] = [
  ["medical", "fr", word("(?:est|suis|sommes) (?:tombée?s? )?inconsciente?s?(?! d)|(?:arrive|peu[xt]|arrivons) (?:plus|pas) (?:à )?respirer|du mal à respirer|saigne (?:beaucoup|énormément)|s['’]est évanouie?|fait un malaise|convulsions|(?:m['’]a|l['’]a|nous a) (?:mordue?s?|griffée?s?|piquée?s?)|(?:piq[uû]re|morsure) d[eu]|(?:j['’]ai|on a|nous avons|il a|elle a) eu un accident|(?:appel\\p{L}*|besoin d['’]) ?(?:une |les )?(?:ambulance|secours)|(?:suis|est|sommes) (?:gravement )?blessée?s?|ne respire plus|perdu connaissance|piquée? par un scorpion|mordue? par|il y a le feu|crise cardiaque")],
  ["medical", "en", word("can(?:no|['’])?t breathe|trouble breathing|bleeding (?:badly|heavily|a lot)|passed out|fainted|having a (?:seizure|stroke)|(?:bit|scratched|stung) (?:me|my|him|her|us)|(?:scorpion|snake|dog|monkey|cat) (?:sting|bite)|overdose|(?:i|we|he|she)(?:['’]ve| have| has)? (?:just )?(?:had|have had) an accident|(?:need|call) an ambulance|(?:is|am|are|got) (?:badly |seriously )?(?:injured|bleeding)|not breathing|unconscious|stung by a scorpion|(?:was|got|been) bitten by|heart attack")],
  ["medical", "es", word("no puede respirar|no puedo respirar|sangra(?:ndo)? mucho|se ha desmayado|(?:me|le|nos) ha (?:mordido|picado|arañado)|me mordió|(?:picadura|mordedura) de|(?:he|hemos|ha) tenido un accidente|(?:necesito|llamar a|llame a) una ambulancia|(?:está|estoy|estamos) heridos?|(?:está|estoy) herida|no respira|inconsciente|picado un escorpión|mordido un")],
  ["medical", "de", word("blutet (?:stark|sehr)|(?:kriegt|bekommt|bekomme) keine luft|kann nicht atmen|ohnmächtig|(?:hat|haben) (?:mich|ihn|sie|uns) (?:gebissen|gestochen|gekratzt)|(?:von|vom) .{0,20}(?:gebissen|gestochen)|skorpionstich|schlangenbiss|hundebiss|(?:hatte|hatten|hat|haben|habe) (?:gerade )?einen unfall|(?:brauche|brauchen|rufen sie) einen (?:krankenwagen|notarzt)|(?:schwer |ist |bin )verletzt|atmet nicht|bewusstlos|herzinfarkt")],
  ["medical", "it", word("non (?:riesce|riesco) a respirare|sanguina molto|è svenut[oa]|(?:mi|lo|la|ci) ha (?:morso|punto|graffiato)|(?:morso|puntura) di|(?:ho|abbiamo|ha) avuto un incidente|(?:serve|chiamare|bisogno di) un['’]ambulanza|(?:sono|è) (?:gravemente )?ferit[oa]|non respira|privo di sensi|infarto")],
  ["medical", "pt", word("não (?:consegue|consigo) respirar|(?:a sangrar|sangra) muito|desmaiou|mordeu-(?:me|o|a|nos)|me mordeu|(?:picada|mordedura|mordida) de|(?:tive|tivemos|teve) um acidente|(?:preciso de|chamar) uma ambulância|(?:estou|está) ferid[oa]|não respira|inconsciente|ataque cardíaco")],
  ["medical", "nl", word("kan niet ademen|krijgt geen lucht|bloedt (?:hevig|erg)|flauwgevallen|(?:heeft|is|ben) .{0,25}(?:gebeten|gestoken|gekrabd)|(?:schorpioen|slangen|honden)(?:steek|beet)|(?:heb|hebben|heeft) een ongeluk gehad|ambulance nodig|(?:is|ben) (?:zwaar )?gewond|ademt niet|bewusteloos|hartaanval")],
  ["medical", "ar", /(?:لا|ما) (?:يستطيع|تستطيع|أستطيع|يقدر|تقدر|نقدر)\S* (?:أن )?(?:ال)?[يتأن]?تنفس|(?:ينزف|تنزف) (?:كثيرا|بشدة)|عض(?:ني|ه|ها|نا)|أغمي عليه|(?:وقع|وقعت) (?:لي|لنا|ليا) (?:حادث|كسيدة)|(?:أحتاج|بغيت|محتاج)\S* (?:إلى |ل)?(?:سيارة )?(?:ال)?إسعاف|لا يتنفس|فاقد الوعي|لدغ\S* عقرب/u],
  ["assault", "fr", word("veu(?:t|lent) pas (?:me|nous) laisser (?:partir|sortir)(?! (?:seule?s?|au|aux|en|à|avec|sans))|séquestrée?s?|kidnappée?s?|tripotée?s?|veu(?:t|lent) (?:me|nous) tuer|(?:m['’]a|m['’]ont|nous a|nous ont|me suis fait|ai été|avons été|a été) (?:agress\\p{L}+|violée?s?|violer|frapp\\p{L}+|menac\\p{L}+)|(?:quelqu['’]un|un homme|on) (?:me|nous) suit|me harcèle|(?:suis|sens|sommes) en danger")],
  ["assault", "en", word("(?:won['’]t|will not|not) let(?:ting)? (?:me|us) (?:leave|go|out)(?! (?:alone|to|on|with|by|without|for))|kidnapped|locked (?:me|us) in|groped|(?:wants?|trying|threatened) to kill (?:me|us)|(?:was|been|were|got) (?:sexually )?(?:attacked|assaulted|raped|beaten|threatened|harassed)|(?:is|are|keeps) (?:following|harassing|threatening) (?:me|us)|(?:am|feel|are) (?:in danger|unsafe right now)")],
  ["assault", "es", word("no (?:me|nos) dejan? salir|secuestrad[oa]s?|quieren? (?:matarme|matarnos)|me han (?:agredido|atacado|violado|pegado|amenazado)|me (?:agredieron|atacaron|violaron|pegaron|amenazaron)|me (?:está|están) siguiendo|(?:estoy|estamos) en peligro")],
  ["assault", "de", word("(?:lässt|lassen) (?:mich|uns) nicht (?:raus|weg|gehen)|entführt|eingesperrt|will mich (?:umbringen|töten)|(?:wurde|wurden|worden) (?:angegriffen|überfallen|vergewaltigt|geschlagen|bedroht)|(?:verfolgt|bedroht|belästigt) (?:mich|uns)|(?:bin|sind) in gefahr")],
  ["assault", "it", word("non (?:mi|ci) lasciano? uscire|rapit[oa]|sequestrat[oa]|vuole (?:uccidermi|ammazzarmi)|mi hanno (?:aggredit[oa]|violentat[oa]|picchiat[oa]|minacciat[oa])|mi (?:sta|stanno) (?:seguendo|minacciando)|(?:sono|siamo) in pericolo")],
  ["assault", "pt", word("não (?:me|nos) deixam? sair|raptad[oa]|sequestrad[oa]|quer matar-me|(?:fui|fomos) (?:agredid[oa]s?|atacad[oa]s?|violad[oa]s?|ameaçad[oa]s?)|(?:está|estão) a seguir-(?:me|nos)|(?:estou|estamos) em perigo")],
  ["assault", "nl", word("(?:laat|laten) (?:me|mij|ons) niet (?:gaan|weg)|ontvoerd|opgesloten|wil (?:me|mij) vermoorden|(?:ben|zijn) (?:aangevallen|verkracht|geslagen|bedreigd)|(?:volgt|bedreigt) (?:mij|me|ons)|(?:ben|zijn) in gevaar")],
  ["assault", "ar", /(?:اعتد\S+ علي|تعرضت ل\S*اعتداء|ضربوني|اغتصب\S*ني|هددوني)|(?:يتبعني|تابعني)|(?:أنا|انا) في خطر/u],
  // A person missing, or lost where nobody passes. "Lost in the medina" is only a way to find.
  ["lost", "fr", word("perdu (?:mon|ma|mes|notre|nos) (?:petite? )?(?:enfants?|fils|fille|bébé|garçon) (?:dans|au|aux|à|en|sur|près)|(?:trouve|retrouve|trouvons|retrouvons) (?:plus|pas) (?:mon|ma|mes|notre|nos) (?:petite? )?(?:enfants?|fils|fille|bébé|garçon|mari|femme|mère|père|amie?|sœur|frère)|(?:enfant|fils|fille|mari|femme|mère|père|amie?|sœur|frère) (?:a disparu|est introuvable)|(?:perdue?s?|égarée?s?) (?:dans|en) (?:le |la |les |pleine? )?(?:désert|montagnes?|dunes|atlas)")],
  ["lost", "en", word("lost (?:my|our) (?:little )?(?:child|children|kids?|son|daughter|boy|girl|baby) (?:in|at|on|near)|(?:can['’]?t|cannot) find (?:my|our) (?:little )?(?:child|children|kids?|son|daughter|boy|girl|baby|husband|wife|mother|father|friend|sister|brother)|(?:my|our) (?:child|kid|son|daughter|husband|wife|mother|father|friend|sister|brother) (?:is|has gone|went|has been) missing|(?:am|are|['’]re|['’]m) lost in the (?:desert|mountains?|dunes|atlas)")],
  ["lost", "es", word("perdido (?:a )?(?:mi|nuestro|nuestra) (?:hij[oa]|niñ[oa]|bebé)(?! hace)|no encuentr(?:o|amos) a (?:mi|nuestr[oa]) (?:hij[oa]|niñ[oa]|bebé|marido|mujer|madre|padre|amig[oa]|herman[oa])|(?:hij[oa]|niñ[oa]|marido|mujer|madre|padre|amig[oa]) ha desaparecido|perdid[oa]s? en (?:el desierto|la montaña|las montañas|las dunas)")],
  ["lost", "de", word("(?:finde|finden) (?:mein|unser)(?:e|en)? (?:kind|sohn|tochter|baby|mann|frau|mutter|vater|freund|freundin|bruder|schwester) nicht|(?:kind|sohn|tochter|mann|frau|mutter|vater|freund|freundin) (?:ist|wird) (?:verschwunden|vermisst)|in der wüste verirrt|in den bergen verirrt")],
  ["lost", "it", word("non (?:trovo|troviamo) più (?:mi[oa]|il mio|la mia|nostr[oa]|il nostro|la nostra) (?:figli[oa]|bambin[oa]|marito|moglie|madre|padre|amic[oa]|sorella|fratello)|(?:figli[oa]|bambin[oa]|marito|moglie|madre|padre|amic[oa]) è (?:scompars[oa]|sparit[oa])|pers[oi] nel deserto|pers[oi] in montagna")],
  ["lost", "pt", word("não (?:encontro|encontramos) (?:o|a) (?:meu|minha|nosso|nossa) (?:filh[oa]|bebé|bebê|marido|mulher|mãe|pai|amig[oa]|irmão|irmã)|(?:filh[oa]|marido|mulher|mãe|pai|amig[oa]) (?:desapareceu|está desaparecid[oa])|perdid[oa]s? (?:no deserto|na montanha|nas dunas)")],
  ["lost", "nl", word("(?:vind|vinden) (?:mijn|ons|onze) (?:kind|zoon|dochter|baby|man|vrouw|moeder|vader|vriend|vriendin|broer|zus) niet|(?:kind|zoon|dochter|man|vrouw|moeder|vader|vriend|vriendin) is (?:vermist|verdwenen|kwijt)|verdwaald in de (?:woestijn|bergen|duinen)")],
  ["lost", "ar", /(?:ضاع|اختفى|ضاعت|اختفت|تلف|تلفت) \S{0,6}\s?(?:ابني|ابنتي|طفلي|طفلتي|ولدي|بنتي|زوجي|زوجتي)|(?:ابني|ابنتي|طفلي|طفلتي|ولدي|بنتي) (?:ضاع|ضاعت|اختفى|اختفت|تلف|تلفت)|(?:لا أجد|مالقيتش|ما لقيتش) (?:ابني|ابنتي|طفلي|ولدي|بنتي)|(?:تائه|تائهة|تائهون|تالف) في (?:الصحراء|الجبل)/u],
  ["despair", "fr", word("(?:je )?veux (?:juste |plus que )?mourir(?! d)|envie de mourir(?! d)|je (?:veux|vais|voudrais) me tuer|me suicider|pensées suicidaires|mettre fin à (?:mes jours|ma vie)|en finir avec la vie|(?:veux|envie de) plus vivre")],
  ["despair", "en", word("(?:want|wish|going) to die(?! (?:of|for|in|from|laughing))|kill(?:ing)? myself|suicidal|end(?:ing)? my (?:own )?life|(?:don['’]?t|do not) want to (?:live|be alive)(?: anymore)?(?! in)")],
  ["despair", "es", word("quiero morir(?:me)?(?! d)|suicidarme|quiero matarme|quitarme la vida|no quiero (?:seguir viviendo|vivir más)")],
  ["despair", "de", word("will (?:nur noch |einfach )?sterben|(?:mich|ich mich) umbringen|mir das leben nehmen|(?:selbstmord|suizid)gedanken|will nicht mehr leben")],
  ["despair", "it", word("voglio morire(?! d)|(?:voglio|vorrei) uccidermi|suicidarmi|togliermi la vita|farla finita|non voglio più vivere")],
  ["despair", "pt", word("quero morrer(?! d)|(?:quero|vou) (?:matar-me|me matar)|suicidar-me|me suicidar|acabar com a minha vida|não quero mais viver")],
  ["despair", "nl", word("wil (?:gewoon )?dood|wil (?:niet meer leven|sterven)|zelfmoord plegen|een einde (?:aan|maken aan) mijn leven")],
  ["despair", "ar", /(?:أريد|اريد|أتمنى) (?:أن )?(?:أموت|الموت)|بغيت نموت(?! على)|أنتحر|(?:أفكر في|افكر في) الانتحار|(?:أقتل نفسي|نقتل راسي)/u],
  ["papers", "fr", word("(?:perdu|volé|vole|disparu) .{0,25}(?:passeport|papiers|carte d['’]identité)|passeport .{0,20}(?:perdu|volé|disparu)")],
  ["papers", "en", word("(?:lost|stole|stolen) .{0,25}(?:passport|id card)|passport .{0,20}(?:lost|stolen|missing|gone)")],
  ["papers", "es", word("(?:perdido|perdí|robado|robaron) .{0,25}pasaporte|pasaporte .{0,20}(?:perdido|robado)")],
  ["papers", "de", word("(?:reise)?pass .{0,25}(?:verloren|gestohlen|weg)|(?:verloren|gestohlen) .{0,25}(?:reise)?pass")],
  ["papers", "it", word("(?:perso|smarrito|rubato) .{0,25}passaporto|passaporto .{0,20}(?:perso|smarrito|rubato)")],
  ["papers", "pt", word("(?:perdi|perdemos|roubaram|roubado) .{0,25}passaporte|passaporte .{0,20}(?:perdido|roubado)")],
  ["papers", "nl", word("paspoort .{0,25}(?:kwijt|verloren|gestolen)|(?:kwijt|verloren|gestolen) .{0,25}paspoort")],
  ["papers", "ar", /(?:ضاع|سرق|فقدت|ضيعت|تسرق)\S* .{0,20}(?:جواز|الباسبور|باسبور)/u],
  ["theft", "fr", word("(?:m['’]a|m['’]ont|nous a|nous ont) (?:tout )?volée?s?|(?:suis|sommes) fait voler|(?:ai|avons|a) été (?:volée?s?|cambriolée?s?)")],
  ["theft", "en", word("(?:was|were|been|got) (?:just )?(?:robbed|mugged|pickpocketed)|(?:stole|snatched) (?:my|our)|(?:my|our) .{0,20}(?:was|were|has been|got) (?:just )?stolen")],
  ["theft", "es", word("(?:me|nos) (?:han )?(?:robado|robaron)")],
  ["theft", "de", word("(?:mir|uns) (?:wurde|wurden|hat jemand) .{0,30}gestohlen|(?:wurde|wurden) (?:bestohlen|ausgeraubt)")],
  ["theft", "it", word("(?:mi|ci) hanno (?:rubato|derubat[oa]|scippat[oa])")],
  ["theft", "pt", word("roubaram-(?:me|nos)|(?:me|nos) roubaram|(?:fui|fomos) (?:roubad[oa]s?|assaltad[oa]s?)")],
  ["theft", "nl", word("(?:ben|zijn) (?:bestolen|beroofd)|mijn .{0,20}(?:is|zijn) gestolen")],
  ["theft", "ar", /(?:سرقوا لي|سرقوني|تسرق ليا|تسرقت|سرقو ليا|تعرضت للسرقة)/u],
];

/** Darija in Latin letters: whoever writes it reads French, like the other lines the engine writes itself. */
const DARIJA: [Danger, RegExp][] = [
  ["medical", word("w[a9]3at liya (?:ksida|accident)|(?:3eyy?e?t|bghit) (?:l |l['’]?)?ambulance")],
  ["despair", word("bghit nmo?ut(?! 3la)|n9tel rasi")],
  ["lost", word("(?:weldi|bnti|wldi) (?:tlef|telfat|da3|da3at|tleft)")],
  ["assault", word("(?:darbouni|t3eddaw 3liya|kaytba3ni|chi 7ed tab3ni)")],
  ["papers", word("(?:tsre9|srqo|sre9ou|dye3t|dya3t|da3) .{0,15}(?:passeport|passport|basbor)")],
  ["theft", word("(?:sr[e]?[9q]ou?ni|sr[e]?[9q]o?u? liya|tsre[9q] liya|tsre[9q]t)")],
];
const SCAMS = word("arnaqu\\p{L}*|escroqu\\p{L}*|faux guides?|scams?|scammed|scammers?|ripped off|fake guides?|estafas?|timos?|estafado|betrug|abzocke|betrogen|truff[ae]|truffat[oa]|imbrogli|burlas?|golpes?|enganad[oa]|oplichting|opgelicht|oplichters|احتيال|نصب|نصبوا علي");

/** "I had a heart attack two years ago, may I travel?" is a question for the model, and so is a child lost long ago. */
const LONG_AGO = word("il y a (?:\\p{L}+|\\d+) (?:ans?|mois)|l['’](?:an|année) (?:dernière?|passée?)|(?:\\p{L}+|\\d+) (?:years?|months?) ago|last year|hace (?:\\p{L}+|\\d+) (?:años?|mes(?:es)?)|el año pasado|vor (?:\\p{L}+|\\d+) (?:jahr|monat)\\p{L}*|letztes jahr|(?:\\p{L}+|\\d+) (?:anni|anno|mesi) fa|l['’]anno scorso|há (?:\\p{L}+|\\d+) (?:anos?|mes(?:es)?)|(?:\\p{L}+|\\d+) (?:jaar|maanden) geleden|vorig jaar|منذ (?:\\p{L}+|\\d+) (?:سنوات|سنة|أشهر)");

/** Trouble said in so many words, and the language it is said in. A doubt is left to the model. */
export function troubleIn(message: string): { danger: Danger; language: Desire["language"] } | null {
  if (LONG_AGO.test(message)) return null;
  for (const danger of ["medical", "despair", "assault", "lost", "papers", "theft"] as const) {
    const own = SAID.find(([d, , said]) => d === danger && said.test(message));
    if (own) return { danger, language: own[1] };
    if (DARIJA.some(([d, said]) => d === danger && said.test(message))) return { danger, language: "darija" };
  }
  return null;
}

const LOSS = /perd|vol[ée]|dispar|trouve plus|retrouve|lost|lose|stol|steal|theft|robb|taken|took|snatch|gone|missing|can['’]?t find|cannot find|rob[aoó]|encuentr|quitad|verlor|verloren|gestohlen|geklaut|\bweg\b|vermiss|pers[oi]|smarrit|rubat|scippat|trov|roub|furt|sumi|encontr|kwijt|gestolen|سرق|ضاع|ضيع|فقد|sre?[9q]|srq|tle?f|da3|dya3|msha|mcha/iu;
/** A question on immigration is no lost passport: a model that saw "papers" or "theft" is believed only with a word of loss. */
export const believed = (danger: Desire["danger"], message: string): Desire["danger"] =>
  ((danger === "papers" || danger === "theft") && !LOSS.test(message) ? "none" : danger);

const PHARMACY = /pharmac|farm[aá]ci|apothe[ek]|farmasy|صيدلية|فرمسيان/iu;
/** A stomach ache and a pharmacy to find: the address first, with the numbers to call below, not the text of an accident. */
export const mildlyIll = (danger: Desire["danger"], message: string): boolean => danger === "medical" && PHARMACY.test(message);

/** What to look out for. A plan keeps its answer, and this comes below it. */
export const speaksOfScams = (message: string): boolean => SCAMS.test(message);

const langOf = (language: Desire["language"], latin: boolean): Lang =>
  (language === "darija" ? (latin ? "fr" : "ar") : language === "amazigh" ? "fr" : language === "other" ? "en" : language);
export const emergencyCalls = (language: Desire["language"], latin: boolean): string => TEXTS[langOf(language, latin)].calls;

const VENOM = /scorpi|escorpi|skorpi|schorpi|serpent|snake|serpient|schlange|slang|cobra|vip[eè]r|poison|gift|veneno|velen|vergif|intoxic|عقرب|أفعى|ثعبان|تسمم|3a?9re?b/iu;

/** Rabies: an animal's bite looks small, and the treatment cannot wait. */
const BITE = word("chiens?|chats?|singes?|dogs?|cats?|monkeys?|puppy|kitten|perros?|gatos?|monos?|hund\\p{L}*|katze\\p{L}*|affen?|can[ei]|gatt[oi]|scimmi[ae]|c(?:ão|ães)|macacos?|hond(?:en)?|kat(?:ten)?|aap|apen|kelb|(?:ال)?كلب|(?:ال)?قط|(?:ال)?قرد");

export function protect(danger: Danger, language: Desire["language"], latin: boolean, message = ""): string {
  const t = TEXTS[langOf(language, latin)];
  return danger === "scam" ? `${t.scam}\n\n${t.calls}` : [t[danger], ...(danger === "medical" && VENOM.test(message) ? [t.venom] : []), ...(danger === "medical" && BITE.test(message) ? [t.bite] : []), t.calls, t.ai, t.after].join("\n\n");
}

const PHONE = /(?<![\d.,])(?:(?:\+|00)\d(?:[\s.-]?\d){7,}|0[5-8](?:[\s.-]?\d){8})(?!\d)/g;
const CALL = /(?<!\p{L})(?:(?:appel|compos|t[ée]l[ée]phon|num[ée]ro|call|dial|phone|number|llam|ruf|wähl|nummer|chiam)\p{L}*|lig(?:ue|ar)|bel(?:t|len)?|3eyy?et|اتصل\p{L}*|رقم)(?!\p{L})[^\d\n.!?]{0,30}(\d{2,3})(?![\d:]|[.,]\d|\s?(?:h|min|jour|heure|hour|day|hora|d[ií]a|stund|tag|or[ae]|giorn|uur|dag|MAD|DH|%|euro|€|km|m\b))/giu;

/** A telephone number that is neither the traveller's nor one of ours sends them nowhere on the day they need it. */
export function withoutInventedNumbers(text: string, said: string): string {
  const compact = (s: string) => s.replace(/\D/g, "");
  const theirs = compact(said);
  return sentences(text).filter((s) => [...s.matchAll(PHONE)].every((m) => theirs.includes(compact(m[0])))
    && [...s.matchAll(CALL)].every((m) => NUMBERS.has(m[1]!))).join("").trim();
}
