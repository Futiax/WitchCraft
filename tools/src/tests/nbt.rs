//! The binary format of Minecraft, as far as structures need it.

#[derive(Clone)]
pub enum Tag {
    Byte(i8),
    Int(i32),
    Double(f64),
    Text(String),
    List(Vec<Tag>),
    Map(Map),
}

pub type Map = Vec<(String, Tag)>;

pub fn byte(v: impl Into<i8>) -> Tag {
    Tag::Byte(v.into())
}

impl From<i32> for Tag {
    fn from(v: i32) -> Self {
        Tag::Int(v)
    }
}

impl From<f64> for Tag {
    fn from(v: f64) -> Self {
        Tag::Double(v)
    }
}

impl From<&str> for Tag {
    fn from(v: &str) -> Self {
        Tag::Text(v.into())
    }
}

impl From<String> for Tag {
    fn from(v: String) -> Self {
        Tag::Text(v)
    }
}

impl From<Map> for Tag {
    fn from(v: Map) -> Self {
        Tag::Map(v)
    }
}

impl<T: Into<Tag>, const N: usize> From<[T; N]> for Tag {
    fn from(v: [T; N]) -> Self {
        Tag::List(v.into_iter().map(Into::into).collect())
    }
}

/// map!{"id": "minecraft:stone", "count": 1}
macro_rules! map {
    ($($key:literal: $value:expr),* $(,)?) => { vec![$(($key.to_string(), $crate::tests::nbt::Tag::from($value))),*] as $crate::tests::nbt::Map };
}
pub(crate) use map;

impl Tag {
    fn kind(&self) -> u8 {
        match self {
            Tag::Byte(_) => 1,
            Tag::Int(_) => 3,
            Tag::Double(_) => 6,
            Tag::Text(_) => 8,
            Tag::List(_) => 9,
            Tag::Map(_) => 10,
        }
    }

    fn write(&self, out: &mut Vec<u8>) {
        match self {
            Tag::Byte(v) => out.push(*v as u8),
            Tag::Int(v) => out.extend(v.to_be_bytes()),
            Tag::Double(v) => out.extend(v.to_be_bytes()),
            Tag::Text(v) => text(v, out),
            Tag::List(v) => {
                out.push(v.first().map_or(0, Tag::kind));
                out.extend((v.len() as i32).to_be_bytes());
                v.iter().for_each(|v| v.write(out));
            }
            Tag::Map(v) => {
                for (key, v) in v {
                    out.push(v.kind());
                    text(key, out);
                    v.write(out);
                }
                out.push(0);
            }
        }
    }

    /// A whole file, before it is compressed.
    pub fn file(&self) -> Vec<u8> {
        let mut out = vec![self.kind(), 0, 0];
        self.write(&mut out);
        out
    }
}

fn text(v: &str, out: &mut Vec<u8>) {
    out.extend((v.len() as u16).to_be_bytes());
    out.extend(v.as_bytes());
}
