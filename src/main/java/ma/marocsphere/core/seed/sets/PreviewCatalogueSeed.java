package ma.marocsphere.core.seed.sets;

import java.util.List;

import ma.marocsphere.core.auth.Role;
import ma.marocsphere.core.common.CustomsData;
import ma.marocsphere.core.database.Collections;
import ma.marocsphere.core.seed.SeedContext;
import ma.marocsphere.core.seed.SeedIds;
import ma.marocsphere.core.seed.SeedSet;
import ma.marocsphere.modules.artisans.models.Craft;
import ma.marocsphere.modules.bookings.models.OfferingType;
import ma.marocsphere.modules.catalog.models.ProductCategory;
import ma.marocsphere.modules.experiences.models.ExperienceCategory;
import ma.marocsphere.modules.landmarks.models.PriceCategory;
import org.bson.Document;
import org.springframework.stereotype.Component;

/**
 * The larger catalogue of a preview (D-201): enough cities, places, guides, experiences and crafts for the
 * test site to look alive and for the AI engine to draw real trips. A laptop keeps the small one.
 *
 * <p>The places exist; their coordinates and entry fees are APPROXIMATE. The people, their
 * experiences, their products and every price are invented. Numbers start at 101, after the other sets'.
 */
@Component
public class PreviewCatalogueSeed implements SeedSet {

	static final int FIRST = 101;
	/** Users 201… are the guides, 301… the artisans. */
	private static final int GUIDE_USERS = 100;
	private static final int ARTISAN_USERS = 200;

	record Place(String name, String category, String city, double lat, double lng, int fee, boolean unesco,
			String period, String description) {
	}

	record Outing(String title, ExperienceCategory category, int minutes, int seats, int price, String meetingPoint,
			String description) {
	}

	record Host(String firstName, String lastName, String city, List<String> languages, List<String> specialties,
			int years, int pricePerHour, String bio, List<Outing> outings) {
	}

	record Piece(String name, ProductCategory category, int price, int stock, String material, String description) {
	}

	record Maker(String firstName, String lastName, String city, Craft craft, String bio, List<Piece> pieces) {
	}

	private static final String CISTERN = "Fermée pour travaux depuis 2021 : elle ne se visite pas. Les remparts, eux, sont ouverts.";

	static final List<Place> PLACES = List.of(
			new Place("Médersa Ben Youssef", "MADRASA", "Marrakech", 31.6320, -7.9860, 50, true, "Saadienne (XVIe s.)",
					"Ancienne école coranique, cour de zellige et de cèdre sculpté."),
			new Place("Tombeaux saadiens", "MONUMENT", "Marrakech", 31.6172, -7.9887, 100, true, "Saadienne (XVIe s.)",
					"Nécropole royale, salle des douze colonnes en marbre."),
			new Place("Palais El Badi", "PALACE", "Marrakech", 31.6184, -7.9858, 100, true, "Saadienne (XVIe s.)",
					"Vastes ruines d'un palais d'apparat, cigognes sur les remparts."),
			new Place("Jardins de la Ménara", "GARDEN", "Marrakech", 31.6133, -8.0217, 0, true, "Almohade (XIIe s.)",
					"Oliveraie et grand bassin face à l'Atlas."),
			new Place("Souks de la médina", "SOUK", "Marrakech", 31.6300, -7.9875, 0, true, null,
					"Ruelles des teinturiers, des ferronniers et des babouches."),
			new Place("Médersa Bou Inania", "MADRASA", "Fès", 34.0624, -4.9826, 60, true, "Mérinide (XIVe s.)",
					"Stuc, cèdre et zellige, avec un minaret visible des ruelles."),
			new Place("Bab Boujloud", "FORTIFICATION", "Fès", 34.0617, -4.9840, 0, true, "XXe siècle",
					"La porte bleue, entrée de Fès el-Bali."),
			new Place("Tanneries de Chouara", "SOUK", "Fès", 34.0663, -4.9710, 0, true, "Médiévale",
					"Cuves de teinture du cuir, vues depuis les terrasses."),
			new Place("Jardin Jnan Sbil", "GARDEN", "Fès", 34.0600, -4.9880, 0, false, "XIXe siècle",
					"Allées ombragées, bambous et bassins entre deux médinas."),
			new Place("Médersa Attarine", "MADRASA", "Fès", 34.0650, -4.9737, 20, true, "Mérinide (XIVe s.)",
					"Petite médersa raffinée près du souk des épices."),
			new Place("Kasbah des Oudayas", "KASBAH", "Rabat", 34.0317, -6.8363, 0, true, "Almohade (XIIe s.)",
					"Ruelles blanches et bleues au-dessus de l'océan, jardin andalou."),
			new Place("Site du Chellah", "ARCHAEOLOGICAL_SITE", "Rabat", 34.0067, -6.8206, 70, true, "Romaine et mérinide",
					"Vestiges romains et nécropole mérinide dans un jardin."),
			new Place("Mausolée Mohammed V", "MONUMENT", "Rabat", 34.0237, -6.8214, 0, true, "XXe siècle",
					"Marbre blanc et artisanat marocain, en face de la tour Hassan."),
			new Place("Musée Mohammed VI d'art moderne", "MUSEUM", "Rabat", 34.0157, -6.8337, 40, false, "XXIe siècle",
					"Art moderne et contemporain, expositions temporaires."),
			new Place("Ancienne médina", "MEDINA", "Casablanca", 33.6010, -7.6190, 0, false, null,
					"Petites rues commerçantes entre le port et la ville moderne."),
			new Place("Quartier des Habous", "SOUK", "Casablanca", 33.5780, -7.6060, 0, false, "XXe siècle",
					"Arcades, libraires, olives et pâtisseries."),
			new Place("Corniche d'Aïn Diab", "BEACH", "Casablanca", 33.5940, -7.6700, 0, false, null,
					"Promenade au bord de l'océan, facile avec des enfants."),
			new Place("Bab Mansour", "FORTIFICATION", "Meknès", 33.8927, -5.5651, 0, true, "Alaouite (XVIIIe s.)",
					"Porte monumentale de la ville impériale."),
			new Place("Mausolée Moulay Ismaïl", "RELIGIOUS_SITE", "Meknès", 33.8900, -5.5625, 0, true,
					"Alaouite (XVIIIe s.)", "Cours paisibles, ouvertes aux visiteurs."),
			new Place("Place El Hedim", "SQUARE", "Meknès", 33.8935, -5.5660, 0, true, null,
					"Grande place animée à l'entrée de la médina."),
			new Place("Moulay Idriss Zerhoun", "RELIGIOUS_SITE", "Meknès", 34.0540, -5.5210, 0, false,
					"Idrisside (VIIIe s.)", "Ville sainte accrochée à deux collines, près de Volubilis."),
			new Place("Skala de la ville", "FORTIFICATION", "Essaouira", 31.5145, -9.7725, 0, true, "XVIIIe siècle",
					"Rempart et canons face à l'Atlantique."),
			new Place("Médina d'Essaouira", "MEDINA", "Essaouira", 31.5130, -9.7700, 0, true, "XVIIIe siècle",
					"Ruelles droites, galeries et ateliers de thuya."),
			new Place("Port d'Essaouira", "OTHER", "Essaouira", 31.5100, -9.7740, 0, false, "XVIIIe siècle",
					"Barques bleues, filets et mouettes."),
			new Place("Plage d'Essaouira", "BEACH", "Essaouira", 31.5040, -9.7640, 0, false, null,
					"Longue baie de sable, souvent ventée."),
			new Place("Grottes d'Hercule", "NATURAL_SITE", "Tanger", 35.7600, -5.9393, 80, false, null,
					"Grotte marine dont l'ouverture rappelle la carte de l'Afrique."),
			new Place("Cap Spartel", "NATURAL_SITE", "Tanger", 35.7913, -5.9237, 0, false, null,
					"Là où l'Atlantique rejoint la Méditerranée, avec son phare."),
			new Place("Kasbah de Tanger", "KASBAH", "Tanger", 35.7888, -5.8130, 0, false, "XVIIe siècle",
					"Le haut de la médina, vue sur le détroit."),
			new Place("Grand Socco", "SQUARE", "Tanger", 35.7843, -5.8130, 0, false, null,
					"Place vivante entre la médina et la ville nouvelle."),
			new Place("Kasbah de Chefchaouen", "KASBAH", "Chefchaouen", 35.1687, -5.2622, 80, false, "XVe siècle",
					"Jardin, tour et petit musée au cœur de la ville bleue."),
			new Place("Source Ras El Maa", "NATURAL_SITE", "Chefchaouen", 35.1710, -5.2560, 0, false, null,
					"Cascade et lavoirs au bord de la médina."),
			new Place("Cascades d'Akchour", "NATURAL_SITE", "Chefchaouen", 35.2390, -5.1780, 0, false, null,
					"Marche le long de la rivière, dans le parc de Talassemtane."),
			new Place("Kasbah Taourirt", "KASBAH", "Ouarzazate", 30.9202, -6.9003, 60, false, "XIXe siècle",
					"Ancienne résidence du Glaoui, labyrinthe de pièces en terre."),
			new Place("Oasis de Fint", "NATURAL_SITE", "Ouarzazate", 30.8670, -6.9500, 0, false, null,
					"Palmeraie cachée entre des roches noires."),
			new Place("Gorges du Todgha", "NATURAL_SITE", "Tinghir", 31.5900, -5.5930, 0, false, null,
					"Hautes falaises de part et d'autre d'une rivière."),
			new Place("Kasbah d'Agadir Oufella", "KASBAH", "Agadir", 30.4297, -9.6240, 0, false, "XVIe siècle",
					"Remparts sur la colline, vue sur toute la baie."),
			new Place("Plage d'Agadir", "BEACH", "Agadir", 30.4140, -9.6060, 0, false, null,
					"Grande plage de sable et promenade."),
			new Place("Souk El Had", "SOUK", "Agadir", 30.4110, -9.5780, 0, false, null,
					"Très grand marché couvert : fruits, épices, artisanat."),
			new Place("Remparts de Taroudant", "FORTIFICATION", "Taroudant", 30.4720, -8.8770, 0, false,
					"Saadienne (XVIe s.)", "Murailles ocre autour d'une médina tranquille."),
			new Place("Médina de Tétouan", "MEDINA", "Tétouan", 35.5710, -5.3660, 0, true, "XVe siècle",
					"Médina blanche d'influence andalouse."),
			new Place("Citerne portugaise", "MONUMENT", "El Jadida", 33.2563, -8.5020, 0, true, "XVIe siècle",
					CISTERN),
			new Place("Cité portugaise de Mazagan", "FORTIFICATION", "El Jadida", 33.2570, -8.5010, 0, true, "XVIe siècle",
					"Bastions au-dessus de l'océan."),
			new Place("Forêt de cèdres d'Ifrane", "NATURAL_SITE", "Ifrane", 33.4300, -5.1700, 0, false, null,
					"Grands cèdres et singes magots."),
			new Place("Lac Dayet Aoua", "NATURAL_SITE", "Ifrane", 33.6560, -5.0330, 0, false, null,
					"Lac de montagne, oiseaux et balades faciles."),
			new Place("Dunes de l'Erg Chebbi", "NATURAL_SITE", "Merzouga", 31.1500, -3.9700, 0, false, null,
					"Hautes dunes orangées, surtout belles au lever du soleil."),
			new Place("Palmeraie du Drâa", "NATURAL_SITE", "Zagora", 30.3300, -5.8380, 0, false, null,
					"Dattiers, ksour et jardins le long de l'oued."),
			new Place("Bibliothèque de Tamegroute", "MUSEUM", "Zagora", 30.2600, -5.6800, 20, false, "XVIIe siècle",
					"Manuscrits anciens d'une zaouïa du désert."),
			new Place("Colline des Potiers", "SOUK", "Safi", 32.3020, -9.2370, 0, false, null,
					"Ateliers et fours où l'on façonne la céramique de Safi."),
			new Place("Château de mer", "FORTIFICATION", "Safi", 32.2985, -9.2440, 0, false, "XVIe siècle",
					"Forteresse portugaise sur les vagues."),
			// Positions of these nine: mostly Overture Maps. New places go last: a place's number is its rank.
			new Place("Dar Jamaï, musée national de la musique", "MUSEUM", "Meknès", 33.8938, -5.5666, 30, false, "XIXe siècle",
					"Musée installé dans un ancien palais. Fermé le mardi."),
			new Place("Site archéologique de Lixus", "ARCHAEOLOGICAL_SITE", "Larache", 35.2004, -6.1108, 80, false, null,
					"Ville antique au-dessus de l'estuaire du Loukkos."),
			new Place("Parc Perdicaris", "GARDEN", "Tanger", 35.7914, -5.8615, 0, false, null,
					"Parc boisé face au détroit. L'entrée du palais, à l'intérieur, est payante."),
			new Place("Merja Zerga", "NATURAL_SITE", "Moulay Bousselham", 34.8333, -6.2500, 0, false, null,
					"Lagune connue pour ses oiseaux, surtout en hiver."),
			new Place("Cascades d'Ouzoud", "NATURAL_SITE", "Ouzoud", 32.0148, -6.7209, 0, false, null,
					"Grandes cascades. Ne nourrissez pas les singes."),
			new Place("Imlil", "OTHER", "Imlil", 31.1356, -7.9195, 0, false, null,
					"Village de départ pour les marches autour du Toubkal."),
			new Place("Plage de Legzira", "BEACH", "Sidi Ifni", 29.4398, -10.1211, 0, false, null,
					"Arche de roche rouge. Descendez à marée basse. Une des arches est tombée en 2016."),
			new Place("Oasis de Tighmert", "NATURAL_SITE", "Guelmim", 28.9436, -9.9568, 0, false, null,
					"Palmeraie près de Guelmim. Prévoyez de l'eau et un chapeau."),
			new Place("Lagune de Naïla", "NATURAL_SITE", "Akhfennir", 28.0287, -12.2400, 0, false, null,
					"Lagune et dunes du parc de Khenifiss, riche en oiseaux d'octobre à avril."),
			// Of the team's 108 sites, those with a point. Positions: Wikipedia, OpenStreetMap, Overture Maps; some are the village's.
			new Place("Médina de Marrakech", "MEDINA", "Marrakech", 31.6315, -7.9872, 0, true, null,
					"Entrée libre. Plus calme vers 9 h."),
			new Place("Musée Yves Saint Laurent", "MUSEUM", "Marrakech", 31.6425, -8.0033, 135, false, null,
					"Billets sur le même site que le jardin Majorelle."),
			new Place("Mellah de Marrakech", "MEDINA", "Marrakech", 31.6201, -7.9824, 0, false, null,
					"Quartier libre d'accès. Épaules couvertes à la synagogue."),
			new Place("Oukaïmeden", "NATURAL_SITE", "Oukaïmeden", 31.2052, -7.8623, 0, false, null,
					"Ski et gravures rupestres. La saison dépend de la neige."),
			new Place("Vallée des Aït Bouguemez", "NATURAL_SITE", "Aït Bouguemez", 31.6692, -6.4232, 0, false, null,
					"Grande vallée du Haut Atlas. Prévoyez au moins deux nuits et des espèces."),
			new Place("Mosquée de Tinmel", "MOSQUE", "Tinmel", 30.9847, -8.2286, 0, false, null,
					"Très abîmée par le séisme de 2023, puis en restauration. Vérifiez l'accès avant d'y aller."),
			new Place("Mont Toubkal", "NATURAL_SITE", "Imlil", 31.0596, -7.9151, 0, false, null,
					"Deux jours au moins. Neige et glace en hiver : crampons et expérience."),
			new Place("Lac de Bin el Ouidane", "NATURAL_SITE", "Azilal", 32.1067, -6.4636, 0, false, null,
					"Belle étape au calme."),
			new Place("Fès el-Bali", "MEDINA", "Fès", 34.0625, -4.9725, 0, true, null,
					"Rues libres d'accès. Un guide pour la première demi-journée aide beaucoup. Pas de poussette."),
			new Place("Vallée et gorges du Dadès", "NATURAL_SITE", "Boumalne Dadès", 31.3736, -5.9935, 0, false, null,
					"Vallée et gorges à parcourir de jour. Faites le plein avant de monter."),
			new Place("Kasbah Amridil et palmeraie de Skoura", "KASBAH", "Skoura", 31.0463, -6.5812, 40, false, null,
					"Un guide local évite de tourner en rond dans la palmeraie."),
			new Place("Musée des fossiles Tahiri", "MUSEUM", "Erfoud", 31.3498, -4.2904, 30, false, null,
					"Musée de fossiles, entrée de 30 à 50 MAD."),
			new Place("Khamlia, village gnaoua", "OTHER", "Merzouga", 31.0353, -4.0067, 0, false, null,
					"Village connu pour sa musique gnaoua."),
			new Place("Atlas Studios", "OTHER", "Ouarzazate", 30.9417, -6.9667, 100, false, null,
					"Décors de cinéma, visite d'une heure environ."),
			new Place("Lagune de Dakhla", "NATURAL_SITE", "Dakhla", 23.8312, -15.8723, 0, false, null,
					"Il y a du vent toute l'année : prenez un coupe-vent."),
			new Place("Médina d'Asilah", "MEDINA", "Asilah", 35.4656, -6.0403, 0, false, null,
					"Les peintures des murs changent avec le festival d'été."),
			new Place("Parc national d'Al Hoceïma", "NATURAL_SITE", "Al Hoceïma", 35.2014, -4.1656, 0, false, null,
					"Les sorties en mer dépendent du vent."),
			new Place("Parc national de Talassemtane", "NATURAL_SITE", "Chefchaouen", 35.1300, -5.0800, 0, false, null,
					"Montagnes et forêts autour de Chefchaouen."),
			new Place("Ifrane", "OTHER", "Ifrane", 33.5330, -5.1170, 0, false, null,
					"Fraîche en été, neige possible en hiver."),
			new Place("Parc national de Tazekka", "NATURAL_SITE", "Taza", 34.1000, -4.1833, 0, false, null,
					"Belle randonnée en forêt."),
			new Place("Midelt", "OTHER", "Midelt", 32.6800, -4.7300, 0, false, null,
					"Bonne étape entre Fès et Merzouga."),
			new Place("Sqala du port d'Essaouira", "FORTIFICATION", "Essaouira", 31.5104, -9.7714, 60, false, null,
					"Vue sur le port et les bateaux."),
			new Place("Taghazout, plages de surf", "BEACH", "Taghazout", 30.5449, -9.7116, 0, false, null,
					"Village de surf au nord d'Agadir."),
			new Place("Tafraout", "NATURAL_SITE", "Tafraout", 29.7170, -8.9670, 0, false, null,
					"Rochers roses en fin de journée. Prévoyez des espèces."),
			new Place("Lagune de Oualidia", "NATURAL_SITE", "Oualidia", 32.7355, -9.0444, 0, false, null,
					"Baignade dans la lagune plutôt que dans l'océan."),
			new Place("Plage de Saïdia", "BEACH", "Saïdia", 35.0997, -2.2753, 0, false, null,
					"Station d'été : beaucoup de choses ferment hors saison."));

	static final List<Host> HOSTS = List.of(
			new Host("Samira", "Ouazzani", "Marrakech", List.of("fr", "en", "es"), List.of("Architecture", "Jardins"), 9, 260,
					"Palais, jardins et médersas de la ville rouge.", List.of(
							new Outing("Palais et jardins de Marrakech", ExperienceCategory.HISTORICAL, 180, 8, 320,
									"Entrée du palais de la Bahia", "Deux palais et un jardin, au calme du matin."),
							new Outing("Hammam et savoir-faire du soin", ExperienceCategory.WELLNESS, 120, 4, 400,
									"Fontaine Mouassine", "Savon noir, ghassoul et rituel expliqué."))),
			new Host("Rachid", "Aït Lahcen", "Marrakech", List.of("fr", "en", "ar"), List.of("Atlas", "Randonnée"), 14, 240,
					"Guide de montagne, vallées du Haut Atlas.", List.of(
							new Outing("Journée dans la vallée de l'Ourika", ExperienceCategory.NATURE, 480, 10, 450,
									"Place de la Liberté", "Villages amazighs, rivière et déjeuner chez l'habitant."),
							new Outing("Tour des saveurs de rue", ExperienceCategory.CULINARY, 150, 8, 350,
									"Place Jemaa el-Fna, côté poste", "Dix bouchées salées et sucrées dans la médina."))),
			new Host("Mehdi", "Berrada", "Fès", List.of("fr", "en", "ar"), List.of("Artisanat", "Gastronomie"), 8, 220,
					"Ateliers de la médina et cuisine fassie.", List.of(
							new Outing("Les artisans de Fès", ExperienceCategory.CULTURAL, 180, 8, 300,
									"Place Seffarine", "Dinandiers, tisserands et potiers au travail."),
							new Outing("Pastilla et cuisine fassie", ExperienceCategory.CULINARY, 210, 6, 480,
									"Bab Rcif", "Marché puis cuisine dans une maison de la médina."))),
			new Host("Imane", "Cherkaoui", "Rabat", List.of("fr", "en", "es"), List.of("Histoire", "Musées"), 6, 210,
					"La capitale à pied, entre océan et musées.", List.of(
							new Outing("Rabat, des Oudayas au Chellah", ExperienceCategory.HISTORICAL, 210, 10, 280,
									"Porte des Oudayas", "Deux mille ans d'histoire en une demi-journée."),
							new Outing("Street art et cafés de Rabat", ExperienceCategory.CULTURAL, 120, 8, 200,
									"Gare de Rabat-Ville", "Fresques, galeries et cafés d'artistes."))),
			new Host("Younes", "El Fassi", "Casablanca", List.of("fr", "en"), List.of("Art déco", "Gastronomie"), 7, 230,
					"L'architecture et les tables de Casablanca.", List.of(
							new Outing("Casablanca Art déco", ExperienceCategory.HISTORICAL, 150, 10, 250,
									"Place Mohammed V", "Façades, cinémas et passages des années 1930."),
							new Outing("Marché central et déjeuner de la mer", ExperienceCategory.CULINARY, 180, 8, 420,
									"Entrée du marché central", "Choisir le poisson, puis le partager à table."))),
			new Host("Hajar", "Lamrani", "Meknès", List.of("fr", "ar"), List.of("Histoire", "Terroir"), 10, 190,
					"La ville impériale et ses collines.", List.of(
							new Outing("Meknès impériale", ExperienceCategory.HISTORICAL, 180, 10, 240, "Bab Mansour",
									"Portes, greniers et mausolée de Moulay Ismaïl."),
							new Outing("Volubilis et huile d'olive du Zerhoun", ExperienceCategory.CULTURAL, 300, 8, 420,
									"Place El Hedim", "Ruines romaines puis moulin et dégustation."))),
			new Host("Zineb", "Bouchra", "Essaouira", List.of("fr", "en", "es"), List.of("Musique gnaoua", "Mer"), 9, 200,
					"Le vent, la musique et les ateliers de thuya.", List.of(
							new Outing("Médina et ateliers de thuya", ExperienceCategory.CULTURAL, 150, 10, 220,
									"Place Moulay Hassan", "Marqueteurs, galeries et remparts."),
							new Outing("Initiation au surf dans la baie", ExperienceCategory.ADVENTURE, 120, 6, 350,
									"Plage, côté sud", "Première leçon, matériel compris."),
							new Outing("Soirée de musique gnaoua", ExperienceCategory.CULTURAL, 120, 12, 260,
									"Bab Sbaa", "Rencontre avec un maâlem, guembri et qraqeb."))),
			new Host("Anas", "Temsamani", "Tanger", List.of("fr", "en", "es", "ar"), List.of("Histoire", "Littérature"), 11,
					220, "La ville du détroit et ses écrivains.", List.of(
							new Outing("Tanger des écrivains", ExperienceCategory.CULTURAL, 150, 10, 240, "Grand Socco",
									"Cafés, kasbah et légendes de la ville internationale."),
							new Outing("Cap Spartel et grottes d'Hercule", ExperienceCategory.NATURE, 210, 8, 320,
									"Port de Tanger-Ville", "La rencontre des deux mers, en demi-journée."))),
			new Host("Nour", "Akhrif", "Chefchaouen", List.of("fr", "es", "ar"), List.of("Randonnée", "Photographie"), 5, 180,
					"La ville bleue et les sentiers du Rif.", List.of(
							new Outing("Chefchaouen en photos", ExperienceCategory.CULTURAL, 120, 8, 200,
									"Place Outa el-Hammam", "Les plus belles ruelles, tôt le matin."),
							new Outing("Randonnée aux cascades d'Akchour", ExperienceCategory.ADVENTURE, 360, 10, 380,
									"Place Outa el-Hammam", "Rivière, cascades et pique-nique."))),
			new Host("Lahcen", "Ouarzazi", "Ouarzazate", List.of("fr", "en", "ar"), List.of("Kasbahs", "Cinéma"), 13, 210,
					"Les kasbahs de terre et la route du cinéma.", List.of(
							new Outing("Aït-Ben-Haddou au coucher du soleil", ExperienceCategory.HISTORICAL, 180, 10, 300,
									"Kasbah Taourirt", "Le ksar, son grenier et ses familles."),
							new Outing("Oasis de Fint et pain cuit au sable", ExperienceCategory.NATURE, 240, 8, 340,
									"Kasbah Taourirt", "Palmeraie, jardins et goûter au village."))),
			new Host("Brahim", "Oubassou", "Merzouga", List.of("fr", "en", "es"), List.of("Désert", "Astronomie"), 15, 200,
					"Né au bord des dunes de l'Erg Chebbi.", List.of(
							new Outing("Coucher de soleil à dos de dromadaire", ExperienceCategory.ADVENTURE, 150, 10, 350,
									"Entrée des dunes, Hassilabied", "Balade douce et thé sur la dune."),
							new Outing("Nuit d'étoiles dans le désert", ExperienceCategory.NATURE, 180, 12, 300,
									"Entrée des dunes, Hassilabied", "Ciel sans lumière, légendes et constellations."))),
			new Host("Malika", "Aznag", "Agadir", List.of("fr", "en", "ar"), List.of("Arganier", "Bien-être"), 8, 200,
					"L'argan, la mer et l'arrière-pays.", List.of(
							new Outing("L'huile d'argan avec une coopérative", ExperienceCategory.CULTURAL, 180, 10, 250,
									"Marina d'Agadir", "Casser, moudre, presser : les gestes des femmes de l'arganeraie."),
							new Outing("Yoga face à l'océan", ExperienceCategory.WELLNESS, 90, 10, 180,
									"Promenade, côté nord", "Séance douce au lever du jour."))),
			new Host("Tarik", "Bensouda", "Ifrane", List.of("fr", "en"), List.of("Forêt", "Randonnée"), 7, 200,
					"Les cèdres et les lacs du Moyen Atlas.", List.of(
							new Outing("Balade facile dans la cédraie", ExperienceCategory.NATURE, 180, 12, 260,
									"Lion d'Ifrane", "Cèdres, magots et contes, adaptée aux enfants."))),
			new Host("Fadma", "Aït Atta", "Tinghir", List.of("fr", "ar"), List.of("Montagne", "Culture amazighe"), 10, 190,
					"Les gorges et les villages de l'Atlas.", List.of(
							new Outing("Gorges du Todgha et palmeraie", ExperienceCategory.NATURE, 240, 10, 300,
									"Entrée des gorges", "Sentier, jardins et thé chez une famille."))),
			new Host("Salim", "Draoui", "Zagora", List.of("fr", "en", "ar"), List.of("Désert", "Palmeraie"), 9, 180,
					"La vallée du Drâa et ses ksour.", List.of(
							new Outing("Palmeraie du Drâa à vélo", ExperienceCategory.ADVENTURE, 180, 8, 260,
									"Place centrale de Zagora", "Pistes faciles entre dattiers et ksour."))),
			new Host("Ghita", "Torres", "Tétouan", List.of("fr", "es", "ar"), List.of("Patrimoine andalou"), 6, 180,
					"La médina blanche et ses écoles d'art.", List.of(
							new Outing("Tétouan l'andalouse", ExperienceCategory.HISTORICAL, 150, 10, 220,
									"Place Hassan II", "Portes, souks et maisons andalouses."))));

	static final List<Maker> MAKERS = List.of(
			new Maker("Abdelkrim", "Nejjar", "Essaouira", Craft.WOODWORK, "Bois de thuya, incrusté à la main.", List.of(
					new Piece("Boîte en thuya", ProductCategory.WOODWORK, 220, 25, "thuya", "Couvercle incrusté de citronnier."),
					new Piece("Plateau d'échecs en thuya", ProductCategory.WOODWORK, 780, 6, "thuya", "Cases en thuya et citronnier."))),
			new Maker("Halima", "Seffar", "Fès", Craft.METALWORK, "Cuivre et laiton martelés place Seffarine.", List.of(
					new Piece("Théière en laiton", ProductCategory.METALWORK, 380, 15, "laiton", "Gravée à la main, pour six verres."),
					new Piece("Lanterne ciselée", ProductCategory.METALWORK, 650, 9, "laiton", "Projette des motifs d'étoiles."))),
			new Maker("Omar", "Zellaji", "Fès", Craft.ZELLIGE, "Carreaux taillés au marteau, comme autrefois.", List.of(
					new Piece("Plateau de zellige", ProductCategory.POTTERY_CERAMICS, 540, 10, "terre cuite émaillée",
							"Étoile à huit branches, montée sur bois."))),
			new Maker("Naïma", "Haddad", "Marrakech", Craft.JEWELRY, "Argent et motifs amazighs.", List.of(
					new Piece("Fibule amazighe", ProductCategory.JEWELRY, 460, 14, "argent", "Inspirée des bijoux de l'Atlas."),
					new Piece("Bracelet gravé", ProductCategory.JEWELRY, 390, 18, "argent", "Gravure géométrique, taille réglable."))),
			new Maker("Saïd", "Debbagh", "Marrakech", Craft.LEATHERWORK, "Cuir cousu à la main près de Bab Debbagh.", List.of(
					new Piece("Pouf en cuir", ProductCategory.LEATHERWORK, 620, 12, "cuir de chèvre", "Cousu main, vendu sans garnissage."),
					new Piece("Ceinture tressée", ProductCategory.LEATHERWORK, 190, 30, "cuir de vache", "Boucle en laiton."))),
			new Maker("Rkia", "Aït Baha", "Agadir", Craft.WEAVING, "Laine de l'Anti-Atlas, motifs de famille.", List.of(
					new Piece("Tapis Aït Baha", ProductCategory.CARPETS_RUGS, 2900, 4, "laine", "Motifs géométriques, teintures végétales."))),
			new Maker("Hamza", "Chaouni", "Chefchaouen", Craft.WEAVING, "Couvertures et mendils du Rif.", List.of(
					new Piece("Mendil rayé du Rif", ProductCategory.TEXTILES, 240, 22, "coton", "Rayures rouges et blanches traditionnelles."),
					new Piece("Couverture en laine", ProductCategory.TEXTILES, 680, 8, "laine", "Tissée au métier à bras."))),
			new Maker("Aïcha", "Slaoui", "Rabat", Craft.EMBROIDERY, "Point de Rabat, au fil de soie.", List.of(
					new Piece("Nappe brodée de Rabat", ProductCategory.TEXTILES, 950, 5, "lin et soie", "Trois mois de broderie."))),
			new Maker("Mustapha", "Tamegrouti", "Zagora", Craft.POTTERY, "Émail vert de Tamegroute, four enterré.", List.of(
					new Piece("Bol vert de Tamegroute", ProductCategory.POTTERY_CERAMICS, 120, 40, "argile et manganèse",
							"Chaque vert est unique."),
					new Piece("Chandelier vert", ProductCategory.POTTERY_CERAMICS, 260, 16, "argile et manganèse",
							"Trois branches, émail irrégulier."))),
			new Maker("Latifa", "Bakkali", "Tétouan", Craft.EMBROIDERY, "Broderie andalouse de Tétouan.", List.of(
					new Piece("Coussin brodé andalou", ProductCategory.TEXTILES, 330, 11, "lin", "Fleurs et arabesques colorées."))));

	@Override
	public String id() {
		return "13-preview-catalogue";
	}

	@Override
	public void apply(SeedContext ctx) {
		if (ctx.staff()) {
			return; // a laptop or a test: the small catalogue is enough
		}
		int n = FIRST;
		for (Place p : PLACES) {
			LandmarksSeed.landmark(ctx, n++, p.name(), p.category(), p.city(), p.lat(), p.lng(), centimes(p.fee()),
					p.unesco(), p.period(), p.description());
		}
		// The ministry's ticket office (e-services.minculture.gov.ma, read on 2026-12-30), on a preview seeded with the old fees.
		fee(ctx, 9, 70, 100);
		fee(ctx, numberOf("Grottes d'Hercule"), 60, 80);
		fee(ctx, numberOf("Kasbah de Chefchaouen"), 60, 80);
		// Validated by the MarocSphere team on 2026-12-30.
		fee(ctx, 4, 170, 165);
		fee(ctx, 5, 140, 130);
		fee(ctx, numberOf("Médersa Bou Inania"), 20, 60);
		fee(ctx, numberOf("Kasbah Taourirt"), 20, 60);
		fee(ctx, numberOf("Citerne portugaise"), 60, 0);
		ctx.correct(Collections.LANDMARKS, SeedIds.of(SeedIds.LANDMARKS, numberOf("Citerne portugaise")),
				new Document("description", "Salle voûtée dont l'eau reflète les colonnes."),
				new Document("description", CISTERN));
		guides(ctx);
		artisans(ctx);
	}

	private static int numberOf(String place) {
		return FIRST + PLACES.stream().map(Place::name).toList().indexOf(place);
	}

	private static void fee(SeedContext ctx, int landmark, int wrong, int right) {
		ctx.correct(Collections.LANDMARKS, SeedIds.of(SeedIds.LANDMARKS, landmark), new Document("entryFee", centimes(wrong)),
				new Document("entryFee", centimes(right)).append("priceCategory", PriceCategory.of(centimes(right)).name()));
	}

	private static void guides(SeedContext ctx) {
		int guide = FIRST;
		int experience = FIRST;
		int rule = FIRST;
		for (Host h : HOSTS) {
			AccountsSeed.user(ctx, guide + GUIDE_USERS, "guide" + guide + "@marocsphere.test", Role.GUIDE, h.firstName(),
					h.lastName(), "fr", null);
			AccountsSeed.guide(ctx, guide, guide + GUIDE_USERS, h.city(), h.bio(), h.languages(), h.specialties(),
					h.years(), "GT-TEST-" + guide, centimes(h.pricePerHour()));
			AvailabilitySeed.rule(ctx, rule++, OfferingType.GUIDE, SeedIds.GUIDES, guide, SeedIds.GUIDES, guide,
					AvailabilitySeed.windows(List.of(1, 2, 3, 4, 5, 6), "08:00", "18:00"));
			for (Outing o : h.outings()) {
				ExperiencesSeed.published(ctx, experience, ExperiencesSeed.base(experience, guide, o.title(), o.category(),
						h.city(), o.meetingPoint(), o.minutes(), h.languages(), o.seats(), centimes(o.price()))
					.append("description", o.description()));
				AvailabilitySeed.rule(ctx, rule++, OfferingType.EXPERIENCE, SeedIds.EXPERIENCES, experience, SeedIds.GUIDES,
						guide, AvailabilitySeed.windows(List.of(0, 1, 2, 3, 4, 5, 6), "09:00", "18:00"));
				experience++;
			}
			guide++;
		}
	}

	private static void artisans(SeedContext ctx) {
		customs(ctx, 1, ProductCategory.POTTERY_CERAMICS);
		customs(ctx, 2, ProductCategory.POTTERY_CERAMICS);
		customs(ctx, 3, ProductCategory.LEATHERWORK);
		customs(ctx, 4, ProductCategory.LEATHERWORK);
		int artisan = FIRST;
		int product = FIRST;
		for (Maker m : MAKERS) {
			AccountsSeed.user(ctx, artisan + ARTISAN_USERS, "artisan" + artisan + "@marocsphere.test", Role.ARTISAN,
					m.firstName(), m.lastName(), "fr", null);
			AccountsSeed.artisan(ctx, artisan, artisan + ARTISAN_USERS, m.craft(), m.bio(), m.city(), null, true,
					AccountsSeed.pickup(m.firstName() + " " + m.lastName(), "+212 600 000 " + artisan, "Médina", m.city(),
							"10000"));
			for (Piece p : m.pieces()) {
				ProductsSeed.product(ctx, product++, artisan, p.name(), p.description(), p.category(), List.of(p.material()),
						null, ProductsSeed.sale(centimes(p.price()), p.stock(), 1_000, 30, 20, 15), null, null);
				customs(ctx, product - 1, p.category());
			}
			artisan++;
		}
	}

	/**
	 * What a parcel abroad needs (D-97), also for a preview seeded before it was asked: plausible, never checked with
	 * customs. Data already there stays.
	 */
	private static void customs(SeedContext ctx, int product, ProductCategory category) {
		CustomsData data = switch (category) {
			case WOODWORK -> new CustomsData("442090", "Handmade inlaid wooden article", "Wood", "MA");
			case METALWORK -> new CustomsData("741980", "Handmade engraved brassware", "Brass", "MA");
			case POTTERY_CERAMICS -> new CustomsData("691200", "Handmade glazed earthenware", "Clay", "MA");
			case JEWELRY -> new CustomsData("711311", "Handmade silver jewelry", "Silver", "MA");
			case LEATHERWORK -> new CustomsData("420500", "Handmade leather goods", "Leather", "MA");
			case CARPETS_RUGS -> new CustomsData("570110", "Hand-knotted wool carpet", "Wool", "MA");
			default -> new CustomsData("630790", "Handwoven household textile", "Cotton, wool or linen", "MA");
		};
		ctx.setIfAbsent(Collections.PRODUCTS, SeedIds.of(SeedIds.PRODUCTS, product), "sale.customs", ctx.toDocument(data));
	}

	/** Prices above are in dirhams. */
	private static long centimes(int dirhams) {
		return dirhams * 100L;
	}
}
